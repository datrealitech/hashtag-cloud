package dev.realitech.hashcloud

import android.app.Application
import dev.realitech.hashcloud.data.CloudRepository

class HashCloudApp : Application() {
    val repository: CloudRepository by lazy { CloudRepository(filesDir) }
}
