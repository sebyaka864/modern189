#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod auth;
mod install;
mod java;
mod launch;
mod net;

use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex};
use std::time::Duration;

use anyhow::{Context, Result};
use eframe::egui;

use auth::Account;
use install::Home;
use launch::Settings;

/// What the worker thread reports to the window.
#[derive(Default)]
struct Status {
    busy: bool,
    running: bool,
    text: String,
    progress: f32,
    error: Option<String>,
    /// A Microsoft sign-in waiting for its code to be entered: code and page.
    device: Option<(String, String)>,
    signed_in: Option<Account>,
    installed: Option<String>,
}

type Shared = Arc<Mutex<Status>>;

/// Updates modern189 if a newer release is out, fetches what is missing, signs in again and starts the game.
fn play(home: &Home, settings: &Settings, zip: Option<&Path>, report: &(dyn Fn(&str, f32) + Sync)) -> Result<(std::process::Child, Account)> {
    let agent = net::agent();
    match zip {
        Some(zip) => {
            let version = zip.file_name().and_then(|n| n.to_str()).and_then(|n| n.strip_prefix("modern189-"))
                .and_then(|n| n.strip_suffix("-prism.zip")).unwrap_or("local").to_string();
            install::install_zip(home, zip, &version)?;
        }
        None => {
            report("Looking for updates", 0.0);
            match install::latest_release(&agent) {
                Ok(release) if home.installed_version().as_deref() != Some(release.version.as_str()) => {
                    let file = home.path(&format!("cache/modern189-{}-prism.zip", release.version));
                    report(&format!("Downloading modern189 {}", release.version), 0.0);
                    net::download(&agent, &net::Job::new(release.zip_url.clone(), file.clone(), None))?;
                    install::install_zip(home, &file, &release.version)?;
                    let _ = std::fs::remove_file(&file);
                }
                Ok(_) => {}
                Err(e) if home.installed_version().is_some() => report(&format!("No update check ({e})"), 0.0),
                Err(e) => return Err(e.context("cannot reach GitHub to download modern189")),
            }
        }
    }
    let plan = install::prepare(home, &agent, report)?;
    let java = match java::find(home) {
        Some(java) => java,
        None => java::download(home, &agent, report)?,
    };
    let account = match &settings.account {
        Some(account) if account.microsoft() => {
            report("Signing in", 1.0);
            auth::refresh(&agent, &settings.microsoft_client_id, account)?
        }
        _ => Account::offline(settings.name.trim()),
    };
    report("Starting the game", 1.0);
    let child = launch::start(home, &java::windowless(&java), &plan, settings, &account)?;
    Ok((child, account))
}

/// `--play [--name NAME] [--zip FILE]`: install if needed and start without a window, waiting for the game to end.
fn headless(args: &[String]) -> Result<i32> {
    let home = Home::locate();
    let mut settings = Settings::load(&home);
    let value = |flag: &str| args.iter().position(|a| a == flag).and_then(|i| args.get(i + 1)).cloned();
    if let Some(name) = value("--name") {
        settings.name = name;
        settings.account = None;
    }
    let zip = value("--zip").map(PathBuf::from);
    let report = |text: &str, progress: f32| println!("[launcher] {text} {:.0}%", progress * 100.0);
    let (mut child, account) = play(&home, &settings, zip.as_deref(), &report)?;
    println!("[launcher] game started as {}, log: {}", account.name, launch::log_file(&home).display());
    Ok(child.wait()?.code().unwrap_or(1))
}

struct App {
    home: Home,
    settings: Settings,
    status: Shared,
}

impl App {
    fn new(cc: &eframe::CreationContext<'_>) -> App {
        cc.egui_ctx.set_visuals(egui::Visuals::dark());
        let home = Home::locate();
        let settings = Settings::load(&home);
        let status = Status { installed: home.installed_version(), ..Default::default() };
        App { home, settings, status: Arc::new(Mutex::new(status)) }
    }

    fn spawn(&self, ctx: &egui::Context, work: impl FnOnce(&Home, &Shared, &(dyn Fn(&str, f32) + Sync)) -> Result<()> + Send + 'static) {
        {
            let mut s = self.status.lock().unwrap();
            s.busy = true;
            s.error = None;
        }
        let (home, status, ctx) = (self.home.clone(), self.status.clone(), ctx.clone());
        std::thread::spawn(move || {
            let report = |text: &str, progress: f32| {
                let mut s = status.lock().unwrap();
                s.text = text.to_string();
                s.progress = progress;
                ctx.request_repaint();
            };
            let result = work(&home, &status, &report);
            let mut s = status.lock().unwrap();
            s.busy = false;
            s.device = None;
            s.installed = home.installed_version();
            if let Err(e) = result {
                s.error = Some(format!("{e:#}"));
                s.text.clear();
            }
            ctx.request_repaint();
        });
    }

    fn start_game(&mut self, ctx: &egui::Context) {
        let _ = self.settings.save(&self.home);
        let settings = self.settings.clone();
        self.spawn(ctx, move |home, status, report| {
            let (mut child, account) = play(home, &settings, None, report)?;
            if account.microsoft() {
                let mut saved = settings.clone();
                saved.account = Some(Account { access_token: String::new(), ..account.clone() });
                saved.save(home)?;
            }
            {
                let mut s = status.lock().unwrap();
                s.running = true;
                s.text = format!("Playing as {}", account.name);
            }
            let exit = child.wait()?;
            status.lock().unwrap().running = false;
            report("", 0.0);
            if !exit.success() {
                anyhow::bail!("the game stopped with code {}; see {}", exit.code().unwrap_or(-1),
                    launch::log_file(home).display());
            }
            Ok(())
        });
    }

    fn sign_in(&mut self, ctx: &egui::Context) {
        let client_id = self.settings.microsoft_client_id.clone();
        self.spawn(ctx, move |_, status, report| {
            let agent = net::agent();
            report("Signing in with Microsoft", 0.0);
            let code = auth::device_code(&agent, &client_id)?;
            status.lock().unwrap().device = Some((code.user_code.clone(), code.verification_uri.clone()));
            open(&code.verification_uri);
            let account = auth::finish(&agent, &client_id, &code)?;
            status.lock().unwrap().signed_in = Some(account);
            report("", 0.0);
            Ok(())
        });
    }
}

fn open(target: &str) {
    #[cfg(windows)]
    let _ = std::process::Command::new("explorer").arg(target).spawn();
    #[cfg(not(windows))]
    let _ = std::process::Command::new("xdg-open").arg(target).spawn();
}

impl eframe::App for App {
    fn ui(&mut self, ui: &mut egui::Ui, _frame: &mut eframe::Frame) {
        let ctx = &ui.ctx().clone();
        let (busy, running) = {
            let mut s = self.status.lock().unwrap();
            if let Some(account) = s.signed_in.take() {
                self.settings.account = Some(Account { access_token: String::new(), ..account });
                let _ = self.settings.save(&self.home);
            }
            (s.busy, s.running)
        };
        egui::CentralPanel::default().show(ui, |ui| {
            ui.add_space(8.0);
            ui.heading(egui::RichText::new("modern189").size(30.0).strong());
            let installed = self.status.lock().unwrap().installed.clone();
            ui.label(egui::RichText::new(match installed {
                Some(v) => format!("Forge 1.8.9 on Java 25 · {v} installed"),
                None => "Forge 1.8.9 on Java 25 · downloaded at the first start".into(),
            }).weak());
            ui.add_space(14.0);

            ui.add_enabled_ui(!busy, |ui| {
                match self.settings.account.clone() {
                    Some(account) if account.microsoft() => {
                        ui.horizontal(|ui| {
                            ui.label(format!("Microsoft account: {}", account.name));
                            if ui.button("Sign out").clicked() {
                                self.settings.account = None;
                                let _ = self.settings.save(&self.home);
                            }
                        });
                    }
                    _ => {
                        ui.horizontal(|ui| {
                            ui.label("Name");
                            ui.add(egui::TextEdit::singleline(&mut self.settings.name).char_limit(16).desired_width(160.0));
                        });
                        let can = !self.settings.microsoft_client_id.trim().is_empty();
                        let button = ui.add_enabled(can, egui::Button::new("Sign in with Microsoft"));
                        let button = if can { button } else {
                            button.on_disabled_hover_text(
                                "Needs an Azure application approved by Mojang (microsoft_client_id in launcher.json). \
                                 Until then the name above works in singleplayer and on offline-mode servers.")
                        };
                        if button.clicked() {
                            self.sign_in(ctx);
                        }
                    }
                }
                ui.add_space(6.0);
                ui.horizontal(|ui| {
                    ui.label("Memory");
                    ui.add(egui::Slider::new(&mut self.settings.memory_mb, 2048..=16384).step_by(512.0).suffix(" MB"));
                });
            });

            if let Some((code, uri)) = self.status.lock().unwrap().device.clone() {
                ui.add_space(8.0);
                ui.horizontal(|ui| {
                    ui.label(format!("Open {uri} and enter"));
                    ui.label(egui::RichText::new(&code).monospace().strong().size(18.0));
                    if ui.small_button("Copy").clicked() {
                        ctx.copy_text(code.clone());
                    }
                });
            }

            ui.add_space(14.0);
            let name_ok = self.settings.account.as_ref().is_some_and(|a| a.microsoft())
                || (3..=16).contains(&self.settings.name.trim().len())
                    && self.settings.name.trim().chars().all(|c| c.is_ascii_alphanumeric() || c == '_');
            let label = if running { "Playing" } else if busy { "Please wait" } else { "Play" };
            let play = egui::Button::new(egui::RichText::new(label).size(20.0)).min_size(egui::vec2(ui.available_width(), 44.0));
            if ui.add_enabled(!busy && name_ok, play).clicked() {
                self.start_game(ctx);
            }
            if !name_ok {
                ui.label(egui::RichText::new("A name is 3 to 16 letters, digits or _").weak());
            }

            let s = self.status.lock().unwrap();
            if busy && !running && !s.text.is_empty() {
                ui.add_space(8.0);
                ui.add(egui::ProgressBar::new(s.progress).text(&s.text));
            } else if !s.text.is_empty() {
                ui.label(&s.text);
            }
            if let Some(error) = &s.error {
                ui.add_space(8.0);
                ui.colored_label(egui::Color32::from_rgb(0xF2, 0x6D, 0x6D), error);
            }
            drop(s);

            ui.with_layout(egui::Layout::bottom_up(egui::Align::LEFT), |ui| {
                ui.horizontal(|ui| {
                    if ui.link("Game folder").clicked() {
                        let _ = std::fs::create_dir_all(self.home.game());
                        open(&self.home.game().display().to_string());
                    }
                    if ui.link("Log").clicked() {
                        open(&launch::log_file(&self.home).display().to_string());
                    }
                    if ui.link("Releases").clicked() {
                        open(&format!("https://github.com/{}/releases", install::REPO));
                    }
                });
            });
        });
        if busy {
            ctx.request_repaint_after(Duration::from_millis(200));
        }
    }

    fn on_exit(&mut self) {
        let _ = self.settings.save(&self.home);
    }
}

fn main() -> Result<()> {
    let args: Vec<String> = std::env::args().collect();
    if args.iter().any(|a| a == "--play") {
        std::process::exit(headless(&args)?);
    }
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default().with_title("modern189 Launcher").with_inner_size([440.0, 380.0])
            .with_resizable(false),
        ..Default::default()
    };
    eframe::run_native("modern189 Launcher", options, Box::new(|cc| Ok(Box::new(App::new(cc)))))
        .map_err(|e| anyhow::anyhow!("{e}"))
        .context("cannot open the launcher window")
}
