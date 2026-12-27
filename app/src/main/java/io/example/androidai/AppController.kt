package io.example.androidai

import android.app.Application
import android.util.Log
import androidx.room.Room
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.initialize

class AppController : Application() {
    val roastDatabase by lazy {
        Room.databaseBuilder(this, RoastDatabase::class.java, "roasts.db").build()
    }

    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(context = this)
        Firebase.appCheck.installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance(),
        )
        Firebase.appCheck.getToken(false)
            .addOnSuccessListener { Log.d("AppCheck", "Debug token fetch succeeded") }
            .addOnFailureListener { Log.e("AppCheck", "Debug token fetch failed", it) }
    }
}