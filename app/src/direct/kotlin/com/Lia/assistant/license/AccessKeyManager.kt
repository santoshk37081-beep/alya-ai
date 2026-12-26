package com.Lia.assistant.license

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LicenseInfo(
    val active: Boolean = true,
    val plan: String = "Personal",
    val status: String = "Active"
)

object AccessKeyManager {
    private val _info = MutableStateFlow(LicenseInfo())
    val info: StateFlow<LicenseInfo> = _info.asStateFlow()

    fun refreshInfo(ctx: Context) {}
    fun isActive(ctx: Context): Boolean = true
}
