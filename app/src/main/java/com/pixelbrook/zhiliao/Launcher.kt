package com.pixelbrook.zhiliao

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.shatyuka.zhiliao.MainActivity

/** Disabling a live activity alias can close its settings task on Android 16. */
class Launcher : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        })
        finish()
    }
}
