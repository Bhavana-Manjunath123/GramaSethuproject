package com.gramasethu.app

import android.app.Application
import com.google.firebase.FirebaseApp

class GramaSethuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
    }
}
