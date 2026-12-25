package com.harikrishnarao.financetracker.domain

/**
 * Guesses whether a payee is a person (a friend, family, the milkman paid by UPI) rather than
 * a shop or company. Used to sort such payments into [Category.PEOPLE] instead of leaving them
 * "Uncategorised".
 *
 * Works on what bank SMS give us:
 *  - names, often cut short: "Pratibha RAO AL", "RAMESH KUMAR", "S Venkatesh"
 *  - UPI IDs: "ramesh123@oksbi", "9876543210@ybl"
 */
object PersonName {

    /** Words that mean a business, never a person. Matched as whole words. */
    private val businessWords = setOf(
        "services", "service", "enterprises", "enterprise", "traders", "trader", "trading", "pvt", "private",
        "ltd", "limited", "llp", "inc", "co", "company", "corp", "corporation", "mart", "store", "stores",
        "shop", "shoppe", "agency", "agencies", "industries", "solutions", "tech", "technologies", "technology",
        "centre", "center", "hotel", "restaurant", "cafe", "foods", "food", "stall", "bhandar", "kendra",
        "sons", "brothers", "bros", "associates", "motors", "auto", "automobiles", "electricals", "electronics",
        "medical", "medicals", "pharma", "chemist", "clinic", "hospital", "school", "college", "academy",
        "institute", "foundation", "trust", "bank", "finance", "fintech", "payments", "payment", "pay",
        "gateway", "razorpay", "paytm", "phonepe", "gpay", "cashfree", "billdesk", "payu", "ccavenue", "bharatpe",
        "india", "international", "global", "retail", "wholesale", "supermarket", "general", "collection",
        "fashion", "garments", "jewellers", "jewellery", "studio", "salon", "parlour", "works", "house",
        "point", "zone", "hub", "world", "express", "online", "digital", "communications", "telecom",
        "petroleum", "filling", "station", "travels", "tours", "transport", "logistics", "courier",
        "provision", "provisions", "stationery", "books", "depot", "mandir", "temple", "society",
        "association", "club", "fitness", "dairy", "farm", "farms", "bakers", "sweet", "sweets", "tea",
        "juice", "wines", "bar", "lodge", "residency", "apartments", "estate", "properties", "builders",
        "constructions", "infra", "systems", "networks", "labs", "ventures", "group", "merchant", "qr",
        // Money and bill words: card payments, loans, autopays, utilities.
        "card", "cards", "credit", "loan", "loans", "insurance", "mutual", "fund", "funds", "securities",
        "capital", "broking", "nach", "ach", "ecs", "autopay", "mandate", "upi", "neft", "imps", "rtgs", "atm",
        "cash", "wallet", "recharge", "bill", "bills", "electricity", "water", "gas", "power", "energy",
        "municipal", "govt", "government", "tax", "gst", "irctc", "railways", "charges", "interest", "emi",
        // Brands that come as two words.
        "google", "apple", "microsoft", "play", "media", "cloud", "prime", "amazon", "flipkart", "jio",
        "airtel", "vodafone", "tata", "reliance", "adani", "bajaj", "hdfc", "icici", "sbi", "axis", "kotak",
    )

    /** UPI ID starts that belong to shop QR codes, not people. */
    private val merchantVpa = Regex(
        """^(paytmqr|paytm[-.]|q\d{4,}|bharatpe|gpay-\d|mab\.|ombk\.|upiqr|qr|pos|bqr|yespay|ibkpos|msme|stq|razorpay|rzp|cf\.|payu|cashfree)""",
    )

    fun looksLikePerson(payee: String?): Boolean {
        val raw = payee?.trim().orEmpty()
        if (raw.isEmpty()) return false
        return if ('@' in raw) vpaLooksPersonal(raw.lowercase()) else nameLooksPersonal(raw)
    }

    private fun vpaLooksPersonal(vpa: String): Boolean {
        val local = vpa.substringBefore('@')
        if (local.isEmpty() || merchantVpa.containsMatchIn(local)) return false
        // A mobile number as UPI ID: usually a person (or a tiny stall run by one).
        if (Regex("""^(\+?91)?[6-9]\d{9}(-\d+)?$""").matches(local)) return true
        val letters = local.replace(Regex("""[^a-z]"""), " ").trim()
        if (letters.length < 3) return false
        val words = letters.split(Regex("""\s+"""))
        if (words.any { it in businessWords }) return false
        if (businessWords.any { it.length >= 6 && letters.replace(" ", "").contains(it) }) return false
        // Names with a few digits ("ramesh123", "priya.k") are typical personal UPI IDs.
        return Regex("""^[a-z]+(?:[._-][a-z]+)*[._-]?\d{0,6}$""").matches(local)
    }

    private fun nameLooksPersonal(name: String): Boolean {
        if (name.any { it.isDigit() }) return false
        val words = name.lowercase().replace(Regex("""[.,']"""), " ").trim().split(Regex("""\s+"""))
        if (words.size !in 2..4) return false
        if (words.any { w -> w.any { !it.isLetter() } }) return false
        if (words.any { it in businessWords }) return false
        // At least one real name part; the rest may be initials ("S Venkatesh", "Rao AL").
        return words.any { it.length >= 3 }
    }
}
