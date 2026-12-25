package com.example.core

enum class CheckType(val label: String) {
    WEBSITE_CHECK("Website Check"),
    SITE_CRAWL("Site Crawl"),
    CONTENT_CHANGE("Content Change"),
    SCREENSHOT("Screenshot"),
}

enum class ViewportMode(val label: String) {
    MOBILE("Mobile"),
    DESKTOP("Desktop"),
    BOTH("Both"),
}

enum class CheckFrequency(val label: String, val intervalMinutes: Long) {
    ONCE("Once", 0L),
    HOURLY("Hourly", 60L),
    DAILY("Daily", 24L * 60L),
    WEEKLY("Weekly", 7L * 24L * 60L),
}

enum class MonitorStatus(val label: String) {
    HEALTHY("Healthy"),
    SLOW("Slow"),
    FAILED("Failed"),
    PENDING("Pending"),
}

enum class OverallState(val label: String) {
    READY("Ready"),
    RUNNING("Running"),
    PAUSED("Paused"),
}

enum class VerificationMethod(val label: String) {
    FILE("Verification file"),
    META_TAG("Meta tag"),
}

enum class ProxyType(val label: String) {
    NONE("None"),
    HTTP("HTTP"),
    SOCKS5("SOCKS5"),
}
