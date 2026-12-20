package com.zupp.gestures.service

/**
 * Detects payment / banking apps whose security scanners refuse to run while an accessibility
 * service is enabled. Package-name matching only (no content inspection).
 */
object BankingApps {
    private val PACKAGE_KEYWORDS = listOf(
        // UPI / wallets / payment apps (CRED = com.dreamplug.androidapp)
        "paytm", "phonepe", "gpay", "paisa", "wallet", "dreamplug", "npci", "upiapp",
        "bhim", "mobikwik", "freecharge", "paypal", "amazonpay", "slice", "jupiter",
        "epifi", "postpe", "lazypay", "bajaj",
        // Banks
        "bank", "hdfc", "icici", "sbi", "axis", "kotak", "indusind", "idfc", "yesbank",
        "rbl", "federal", "hsbc", "citibank", "amex", "baroda", "canara",
        "pnb", "unionbank", "aubank", "equitas", "ujjivan", "fincare", "bandhan",
        "standardchartered",
        // Investing / money apps
        "groww", "zerodha", "kite", "indmoney", "upstox",
    )

    /** System UI internals (e.g. the wallet quick-settings plugin) never pause the service. */
    private val IGNORED_PREFIXES = listOf("com.android.systemui", "android")

    /** True when [packageName] looks like a banking / payment / money app. */
    fun isProtectedPackage(packageName: String): Boolean {
        val pkg = packageName.lowercase()
        if (IGNORED_PREFIXES.any { pkg.startsWith(it) }) return false
        return PACKAGE_KEYWORDS.any { pkg.contains(it) }
    }
}
