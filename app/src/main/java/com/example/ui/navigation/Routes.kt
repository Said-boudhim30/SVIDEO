package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface SvideoRoute {
    @Serializable
    data object Home : SvideoRoute

    @Serializable
    data object Folders : SvideoRoute

    @Serializable
    data object Playlists : SvideoRoute

    @Serializable
    data object Settings : SvideoRoute

    @Serializable
    data class Player(val videoId: Long) : SvideoRoute

    @Serializable
    data object HardwareLab : SvideoRoute

    @Serializable
    data object PlaybackSettings : SvideoRoute

    @Serializable
    data object Equalizer : SvideoRoute

    @Serializable
    data object SubtitleSettings : SvideoRoute

    @Serializable
    data object Appearance : SvideoRoute

    @Serializable
    data object KidsSpace : SvideoRoute
}
