package com.shashwat.island.services

/**
 * Maps a delivery/ride app's notification text onto one of the eight stages. If the text does not
 * clearly state a stage we return null; the island then shows the notification text as-is and no
 * progress. Progress is never inferred from time or from earlier notifications.
 */
object DeliveryParser {
    val APPS = mapOf(
        "com.grofers.customerapp" to "Blinkit",
        "com.zeptoconsumerapp" to "Zepto",
        "in.swiggy.android" to "Swiggy",
        "com.application.zomato" to "Zomato",
        "in.amazon.mShop.android.shopping" to "Amazon",
        "com.amazon.mShop.android.shopping" to "Amazon",
        "com.flipkart.android" to "Flipkart",
        "com.ubercab" to "Uber",
        "com.olacabs.customer" to "Ola"
    )

    fun isDeliveryApp(pkg: String) = pkg in APPS

    private val future = Regex("will be delivered|to be delivered|be delivered by|expected|estimated|arrive by|delivery by")

    // Checked from the latest stage backwards so "out for delivery" wins over "placed", etc.
    private val rules: List<Pair<Int, Regex>> = listOf(
        7 to Regex("\\bdelivered\\b|\\bhas arrived\\b|trip (has )?(ended|completed)|reached your destination|order (is )?complete"),
        6 to Regex("arriving (soon|now|in)|arrives in|almost (there|here)|reaching (you|your)|nearby|at your (door|location)|is here|waiting (for you|outside)"),
        5 to Regex("out for delivery|on (the|its|his|her) way|on way to you|heading to you|is coming|en route"),
        4 to Regex("picked up|has picked|collected your order|order picked"),
        3 to Regex("(rider|partner|driver|captain|agent) (has been |is )?(assigned|allotted)|assigned (a|to)|on the way to (pick|the restaurant|store)|heading to (the )?(restaurant|store)|is on the way to pick"),
        2 to Regex("\\bpacked\\b|packing (is )?(done|complete)|ready for (pickup|dispatch)|shipped|dispatched"),
        1 to Regex("preparing|being prepared|getting (it )?ready|packing your|processing your order|confirmed by (the )?restaurant|restaurant (has )?accepted"),
        0 to Regex("order (has been )?(placed|confirmed|received)|booking confirmed|ride confirmed|thanks for (your )?order")
    )

    fun stage(title: String, text: String): Int? {
        val t = "$title. $text".lowercase()
        for ((idx, re) in rules) {
            val m = re.find(t) ?: continue
            // "will be delivered today" is a promise, not a status
            if (idx == 7 && future.containsMatchIn(t) && !Regex("\\bhas been delivered|was delivered|\\bdelivered\\b.{0,15}(at|to)").containsMatchIn(t)) continue
            return idx
        }
        return null
    }
}
