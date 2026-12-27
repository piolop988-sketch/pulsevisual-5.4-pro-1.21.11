package pro.pulsevisual.config;

public enum Theme {
    WINTER_FROST("Winter Frost",   0xFF7AD7FF, 0xFFFFFFFF, 0xD80E1724, 0x528CE6FF),
    NEW_YEAR("New Year",           0xFFFF4D6D, 0xFFFFD166, 0xD81B1015, 0x52FFD166),
    PULSE_PURPLE("Pulse Purple",   0xFF9B5CFF, 0xFF5CE1E6, 0xD8141422, 0x529B5CFF),
    FROST_BLUE("Frost Blue",       0xFF4DA3FF, 0xFF8CE6FF, 0xD8101624, 0x524DA3FF),
    AURORA_CYAN("Aurora Cyan",     0xFF2CE5B5, 0xFF5CA8FF, 0xD80D1B1C, 0x522CE5B5),
    SUNSET_ROSE("Sunset Rose",     0xFFFF5C8A, 0xFFFFB25C, 0xD81F1218, 0x52FF5C8A),
    SOFT_GLASS("Soft Glass",       0xFFBEE3FF, 0xFFE6D6FF, 0x4810182A, 0x62FFFFFF),
    MONO_WHITE("White Glass",      0xFFFFFFFF, 0xFFB8C4D9, 0xD414161B, 0x42FFFFFF);

    public final String displayName;
    public final int primary;
    public final int secondary;
    public final int cardBg;
    public final int borderGlow;

    Theme(String displayName, int primary, int secondary, int cardBg, int borderGlow) {
        this.displayName = displayName;
        this.primary = primary;
        this.secondary = secondary;
        this.cardBg = cardBg;
        this.borderGlow = borderGlow;
    }

    public static Theme byIndex(int index) {
        Theme[] values = values();
        return (index < 0 || index >= values.length) ? WINTER_FROST : values[index];
    }
}
