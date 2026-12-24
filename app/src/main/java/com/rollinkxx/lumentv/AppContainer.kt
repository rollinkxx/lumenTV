package com.rollinkxx.lumentv

import android.content.Context
import com.rollinkxx.lumentv.data.ChannelRepository
import com.rollinkxx.lumentv.data.UserLibrary

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val channelRepository = ChannelRepository(appContext)
    val library = UserLibrary(
        appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
    )

    private companion object {
        const val PREFERENCES_NAME = "lumentv_library"
    }
}
