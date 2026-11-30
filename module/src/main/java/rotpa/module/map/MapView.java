package rotpa.module.map;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Stroke;

import rotp.model.galaxy.Location;
import rotp.ui.RotPUI;
import rotp.ui.main.GalaxyMapPanel;
import rotp.ui.main.MainUI;
import rotp.ui.main.SpriteDisplayPanel;
import rotp.model.Sprite;
import rotpa.core.map.Grid;
import rotpa.core.map.MapFrame;

/**
 * What sighted onlookers see of the map cursor: the main map scrolls so the
 * cursor cell stays on screen (only when it would leave the view), the cell is
 * outlined. The game's hover does not follow the cursor (only Enter changes
 * the side panel), except while targeting an order, where it previews the
 * order to the star under the cursor. The mod's
 * cell size also sets the game's zoom to a comparable view (owner ruling: the
 * game's zoom only declutters; speech ignores it).
 */
final class MapView {
    private MapView() {
    }

    private static final Color OUTLINE = new Color(255, 255, 0);
    private static final Color OUTLINE_SHADOW = new Color(0, 0, 0, 160);

    /** Light-years shown top to bottom for each cell size. */
    static float viewHeight(int size) {
        return Math.max(8f, 16f * Grid.clamp(size));
    }

    /** Sets the game's zoom for this cell size (clamped to the galaxy) and keeps the cell in view. */
    static void zoomFor(int size, MapFrame f, int east, int north) {
        GalaxyMapPanel map = GameMap.mapPanel();
        if (map == null || map.getHeight() <= 0) {
            return;
        }
        float most = Math.max(GameMap.galaxy().width(), GameMap.galaxy().height()) * 1.2f;
        map.setScale(Math.max(4f, Math.min(most, viewHeight(size))));
        map.recenterMapOn(new Location((float) f.gameX(east), (float) f.gameY(north)));
        map.repaint();
    }

    /** Scrolls the map only when the cursor cell would be off the visible part of it. */
    static void keepVisible(MapFrame f, int east, int north, int size) {
        GalaxyMapPanel map = GameMap.mapPanel();
        MainUI main = GameMap.mainUI();
        MapHost host = MapHosts.shown();
        if (map == null || (main == null && host == null) || map.getWidth() <= 0) {
            return;
        }
        float[] box = GameMap.box(f, east, north, size);
        int x0 = map.mapX(box[0]);
        int x1 = map.mapX(box[2]);
        int y0 = map.mapY(box[1]);
        int y1 = map.mapY(box[3]);
        int right = map.getWidth();
        SpriteDisplayPanel panel = host != null ? null : main.displayPanel();
        if (host != null) {
            right = Math.min(right, host.visibleRight());
        } else if (panel != null && panel.isVisible() && panel.getX() > 0) {
            right = Math.min(right, panel.getX()); // the side panel covers the map's right part
        }
        int margin = Math.max(8, map.getHeight() / 20);
        boolean inside = x0 >= margin && x1 <= right - margin && y0 >= margin && y1 <= map.getHeight() - margin;
        if (!inside) {
            map.recenterMapOn(new Location((float) f.gameX(east), (float) f.gameY(north)));
        }
        map.repaint();
    }

    /** The outline over the main map (GalaxyMapPanel.paintComponent's end). */
    static void paint(Object component, Graphics g, MapFrame f, int east, int north, int size) {
        GalaxyMapPanel map = GameMap.mapPanel();
        if (map == null || component != map) {
            return; // only the map the cursor is on (the main map, or a MapHost's)
        }
        float[] box = GameMap.box(f, east, north, size);
        int x0 = map.mapX(box[0]);
        int x1 = map.mapX(box[2]);
        int y0 = map.mapY(box[1]);
        int y1 = map.mapY(box[3]);
        int w = Math.max(6, x1 - x0);
        int h = Math.max(6, y1 - y0);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            Stroke stroke = new BasicStroke(3f);
            g2.setStroke(stroke);
            g2.setColor(OUTLINE_SHADOW);
            g2.drawRect(x0 + 1, y0 + 1, w, h);
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(OUTLINE);
            g2.drawRect(x0, y0, w, h);
        } finally {
            g2.dispose();
        }
    }

    /**
     * The game's hover, as a mouse resting on the cell's lead object would set
     * it (null clears it), only while targeting: a fleet being sent previews
     * the star under it. Otherwise it only clears the hover. Through the game's own hover path, with the
     * mouse-position check bypassed (the real pointer is elsewhere).
     */
    static void hover(Sprite lead) {
        // The cursor never hovers what it is on (owner, 2026-11-30): the side
        // panel changes only on Enter. Except while targeting an order, where
        // the hover is the game's own preview of the order to the star under
        // the cursor (its route and ETA; owner, 2026-11-30).
        GalaxyMap gm = GalaxyMap.current();
        if (gm == null || gm.targeting() == null) {
            lead = null;
        }
        MapHost host = MapHosts.shown();
        if (host != null) {
            host.hover(lead);
            return;
        }
        MainUI main = GameMap.mainUI();
        if (main == null) {
            return;
        }
        // The game's last hovered sprite, not hoveringSprite(): when the side
        // panel consumes the hover (the fleet panel previewing a destination)
        // hoveringSprite() stays null, and comparing with it would skip the
        // unhover that clears the panel's tentative destination and route.
        if (main.lastHoveringSprite() == lead) {
            return;
        }
        main.hoveringOverSprite(lead, true);
        if (lead == null) {
            GalaxyMapPanel map = main.map();
            if (map != null) {
                map.clearHoverSprite();
            }
            main.hoveringSprite(null);
        }
        main.repaint();
    }

    /**
     * Ends a targeting preview on the main map, shown or not (targeting can end
     * because another screen opened): the game's own unhover, as the mouse
     * leaving the star does, so the fleet panel drops its tentative
     * destination, its ETA line and the route it draws.
     */
    static void endPreview() {
        RotPUI ui = RotPUI.instance();
        MainUI main = ui == null ? null : ui.mainUI();
        if (main == null || main.lastHoveringSprite() == null) {
            return;
        }
        main.hoveringOverSprite(null, true);
        GalaxyMapPanel map = main.map();
        if (map != null) {
            map.clearHoverSprite();
        }
        main.hoveringSprite(null);
        main.repaint();
    }

    /** Clears the hover so the side panel shows the selection (hover wins over it). */
    static void clearHover() {
        MapHost host = MapHosts.shown();
        if (host != null) {
            host.hover(null);
            return;
        }
        MainUI main = GameMap.mainUI();
        if (main == null) {
            return;
        }
        if (main.lastHoveringSprite() != null) {
            main.lastHoveringSprite().mouseExit(main.map());
        }
        main.lastHoveringSprite(null);
        main.hoveringSprite(null);
        main.map().clearHoverSprite();
        main.repaint();
    }
}
