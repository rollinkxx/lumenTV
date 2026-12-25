package com.rollinkxx.lumentv

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import com.rollinkxx.lumentv.data.ChannelRepository
import com.rollinkxx.lumentv.data.PlaybackMemory
import com.rollinkxx.lumentv.data.UserLibrary

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val channelRepository = ChannelRepository(appContext)
    val library = UserLibrary(
        appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
    )
    val playbackMemory = PlaybackMemory(
        PreferenceDataStoreFactory.create(
            produceFile = { appContext.preferencesDataStoreFile(PLAYBACK_PREFERENCES_NAME) },
        ),
    )

    private companion object {
        const val PREFERENCES_NAME = "lumentv_library"
        const val PLAYBACK_PREFERENCES_NAME = "lumentv_playback"
    }
}
