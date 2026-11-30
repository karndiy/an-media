package com.anmedia.player.domain.model

enum class SourceType {
    LOCAL_AUDIO,
    LOCAL_VIDEO,
    YOUTUBE
}

enum class StreamMode {
    AUDIO_ONLY,
    VIDEO
}

enum class RepeatMode {
    OFF,
    ONE,
    ALL
}

enum class EqPreset(val label: String) {
    FLAT("Flat"),
    ROCK("Rock"),
    POP("Pop"),
    JAZZ("Jazz"),
    BASS_BOOST("Bass Boost"),
    CUSTOM("Custom")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    CLASSIC("Winamp Classic")
}

/** How hard AnMedia tries to save the user's internet data when streaming from YouTube. */
enum class DataSaverMode(val label: String, val description: String) {
    AUTO("Auto", "Save data on mobile data / hotspots, best quality on Wi-Fi"),
    ALWAYS("Always save data", "Lower quality everywhere (audio ~50-70 kbps, video up to 360p)"),
    OFF("Best quality", "Highest quality everywhere (uses the most data)")
}
