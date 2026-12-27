package pro.pulsevisual.gui;

import pro.pulsevisual.config.Lang;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class NotificationManager {
    public record Toast(String title, String body, boolean enabled, long createdAt) {}
    public static final List<Toast> TOASTS = new CopyOnWriteArrayList<>();

    private NotificationManager() {}

    public static void pushToggle(String name, boolean enabled) {
        TOASTS.add(new Toast(name, Lang.tr(enabled ? "Enabled" : "Disabled"), enabled, System.currentTimeMillis()));
        while (TOASTS.size() > 5) TOASTS.remove(0);
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        TOASTS.removeIf(t -> now - t.createdAt() > 2400L);
    }
}
