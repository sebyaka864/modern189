import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;

/**
 * Draws the loading screen's corner logo (Forge's animated anvil in the official jar) as "modern189":
 * java tools/SplashLogo.java forge/resources/assets/fml/textures/gui/forge.gif
 * The path stays forge.gif because every instance's config/splash.properties names it. 256x256 like the original,
 * shown at a quarter of that size; white, the loading screen's default background.
 */
public class SplashLogo {
    public static void main(String[] args) throws Exception {
        BufferedImage image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 256, 256);
        g.setColor(new Color(0xCB3D35));
        g.fillRoundRect(16, 16, 224, 224, 48, 48);
        g.setColor(Color.WHITE);
        centered(g, new Font(Font.SANS_SERIF, Font.BOLD, 44), "modern", 98);
        centered(g, new Font(Font.SANS_SERIF, Font.BOLD, 104), "189", 200);
        g.dispose();
        File out = new File(args[0]);
        out.getParentFile().mkdirs();
        if (!ImageIO.write(image, "gif", out)) {
            throw new IllegalStateException("no GIF writer");
        }
    }

    private static void centered(Graphics2D g, Font font, String text, int baseline) {
        g.setFont(font);
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(text, (256 - metrics.stringWidth(text)) / 2, baseline);
    }
}
