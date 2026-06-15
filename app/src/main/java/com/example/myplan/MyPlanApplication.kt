package com.example.myplan

import android.app.Application

class MyPlanApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }
}
