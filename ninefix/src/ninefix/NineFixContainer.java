package ninefix;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Scanner;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.DummyModContainer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.LoadController;
import net.minecraftforge.fml.common.ModMetadata;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

public class NineFixContainer extends DummyModContainer {
    public NineFixContainer() {
        super(new ModMetadata());
        ModMetadata meta = getMetadata();
        meta.modId = "ninefix";
        meta.name = "NineFix";
        meta.version = version();
        StringBuilder description = new StringBuilder("Fixes and speed-ups for Minecraft 1.8.9:\n");
        for (String[] option : Config.OPTIONS) {
            description.append("- ").append(option[1]).append(": ").append(option[2]).append('\n');
        }
        meta.description = description.append("\nEach one can be switched off with the Config button or in ")
                .append("config/ninefix.properties.").toString();
        meta.authorList = Arrays.asList("sebyaka864");
        meta.url = "https://github.com/sebyaka864/modern189";
        meta.credits = "Ideas from FastWorkbench, FastFurnace and Chibi";
    }

    private static String version() {
        InputStream in = NineFixContainer.class.getResourceAsStream("/ninefix.version");
        if (in == null) {
            return "dev";
        }
        try {
            return new Scanner(in, "UTF-8").useDelimiter("\\A").next().trim();
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    @Override
    public String getGuiClassName() {
        return "ninefix.ConfigGuiFactory";
    }

    @Override
    public boolean registerBus(EventBus bus, LoadController controller) {
        bus.register(this);
        return true;
    }

    @Subscribe
    public void preInit(FMLPreInitializationEvent event) {
        if (FMLCommonHandler.instance().getSide().isClient()) {
            MinecraftForge.EVENT_BUS.register(new ConfigGui.Saver());
        }
    }

    @Subscribe
    public void postInit(FMLPostInitializationEvent event) {
        if (Boolean.getBoolean("ninefix.selftest")) {
            SelfTest.run();
        }
    }
}
