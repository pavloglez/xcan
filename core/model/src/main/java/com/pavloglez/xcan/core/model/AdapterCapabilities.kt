package com.pavloglez.xcan.core.model

enum class AdapterChipset {
    UNKNOWN,
    ELM327,
    STN
}

data class AdapterCapabilities(
    val chipset: AdapterChipset = AdapterChipset.UNKNOWN,
    val elmVersion: String = "",
    val stnVersion: String? = null,
    val deviceDescription: String? = null,
    val supportsStma: Boolean = false,
    val supportsSecondaryCan: Boolean = false,
    val supportsStpx: Boolean = false,
    val gattProfileName: String = ""
) {
    val isStn: Boolean get() = chipset == AdapterChipset.STN
}
