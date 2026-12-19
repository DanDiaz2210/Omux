package com.omarchylauncher.model

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

@Immutable
data class LauncherAppItem(
    val label: String,
    val packageName: String,
    val activityName: String,
    val componentName: ComponentName,
    val userHandle: UserHandle,
    val profileType: ProfileType,
    val icon: ImageBitmap? = null,
    val glyphIcon: ImageBitmap? = null
) {
    val stableKey: String
        get() = "${profileType.name}:${componentName.flattenToShortString()}:${userHandle.hashCode()}"
}
