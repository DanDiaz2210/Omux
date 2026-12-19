package com.omarchylauncher.model

enum class ProfileType(
    val indexLabel: String,
    val displayName: String
) {
    PERSONAL(indexLabel = "1", displayName = "Personal"),
    WORK(indexLabel = "2", displayName = "Trabajo");

    val tabLabel: String
        get() = "$indexLabel · $displayName"
}
