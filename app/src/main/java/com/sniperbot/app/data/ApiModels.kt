package com.sniperbot.app.data

/** monthlyCredits == 0 মানে মাসিক সীমা নেই / প্রযোজ্য নয়। সীমাগুলো ডিসেম্বর ২০২৬-এর প্রকাশিত প্ল্যান থেকে। */
data class Plan(val id: String, val label: String, val monthlyCredits: Long, val requestsPerSecond: Int)

enum class ApiService(val title: String, val plans: List<Plan>) {
    HELIUS(
        "Helius",
        listOf(
            Plan("free", "Free", 1_000_000, 10),
            Plan("developer", "Developer", 10_000_000, 50),
            Plan("business", "Business", 100_000_000, 200),
            Plan("professional", "Professional", 200_000_000, 500),
        ),
    ),
    JUPITER(
        "Jupiter",
        listOf(
            Plan("free", "Free", 0, 1),
            Plan("developer", "Developer", 25_000_000, 10),
            Plan("launch", "Launch", 100_000_000, 50),
            Plan("pro", "Pro", 500_000_000, 150),
        ),
    ),
    PUMPPORTAL("PumpPortal (পেইড stream)", emptyList()),
    TELEGRAM("Telegram bot token", emptyList());

    fun plan(id: String?): Plan? = plans.firstOrNull { it.id == id } ?: plans.firstOrNull()
}

object KeyRules {
    private val telegram = Regex("""\d+:[A-Za-z0-9_-]{20,}""")

    /** ঠিক থাকলে null, নাহলে সমস্যার বিবরণ। */
    fun problem(service: ApiService, key: String): String? = when {
        key.isEmpty() -> "key খালি"
        key.length !in 8..256 -> "key-এর দৈর্ঘ্য ঠিক নয়"
        key.any { it.code !in 33..126 } -> "key-তে ফাঁকা বা অচেনা অক্ষর আছে"
        service == ApiService.TELEGRAM && !telegram.matches(key) -> "Telegram token-এর ধরন ঠিক নয় (123456:ABC...)"
        else -> null
    }

    fun mask(key: String): String = "••••" + key.takeLast(4)
}
