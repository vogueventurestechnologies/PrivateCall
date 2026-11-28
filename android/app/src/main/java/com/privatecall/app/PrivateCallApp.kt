package com.privatecall.app

import android.app.Application
import android.util.Log

class PrivateCallApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Log.i("PrivateCallApp", "PrivateCall Application initialized.")
    }
}
