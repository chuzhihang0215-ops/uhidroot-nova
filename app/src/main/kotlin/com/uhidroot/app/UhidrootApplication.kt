package com.uhidroot.app

import android.app.Application
import com.uhidroot.app.data.AndroidUhidrootRepository
import com.uhidroot.app.domain.repository.UhidrootRepository

/** Application composition root. It is the only place that binds data implementations to domain ports. */
class UhidrootApplication : Application() {
    fun createRepository(): UhidrootRepository = AndroidUhidrootRepository(this)
}
