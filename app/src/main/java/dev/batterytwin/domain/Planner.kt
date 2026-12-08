package dev.batterytwin.domain

object Planner {
    private val words: Map<String, Number> = mapOf("one" to 1,"two" to 2,"three" to 3,"four" to 4,"five" to 5,"ten" to 10,"half an" to 0.5)
    private val names = linkedMapOf(
        ActivityKind.Recording to "video recording|record(?:ing)?(?: video)?", ActivityKind.Call to "video calls?|video meetings?|meetings?",
        ActivityKind.Navigation to "navigation|navigate|maps|gps", ActivityKind.Gaming to "gaming|games?",
        ActivityKind.Camera to "camera|photos?|photography", ActivityKind.Streaming to "video streaming|streaming|watch(?:ing)? video",
        ActivityKind.Browsing to "browsing|browse|web", ActivityKind.Audio to "audio(?: playback)?|music",
        ActivityKind.Social to "social media", ActivityKind.Reading to "document reading|reading", ActivityKind.Idle to "idle|standby",
        ActivityKind.Custom to "custom activity"
    )
    private val join=Regex("""\s*(,?\s*followed by|,?\s*and then|,?\s*then|\band\b|\bwhile\b|\balongside\b|,)\s*""")
    private val duration=Regex("""(?<![\w.+−-])(\d+(?:\.\d+)?|half an|one|two|three|four|five|ten)\s*(hours?|hrs?|h|minutes?|mins?|m)\b""")
    fun parse(text: String): List<Task> {
        val clean=text.trim().lowercase().removeSuffix(".").removeSuffix(" before charging")
        require(clean.isNotBlank() && clean.length<=1000) { "Enter an activity and duration." }
        val parts=join.split(clean)
        val joins=join.findAll(clean).map { it.value.trim() }.toList()
        require(parts.size<=64) { "Use at most 64 activities." }
        val tasks=mutableListOf<Task>()
        for ((index,part) in parts.withIndex()) {
            val kinds=names.filterValues { Regex("""\b(?:${it})\b""").containsMatchIn(part) }.keys
            val d=duration.findAll(part).toList().singleOrNull()
            require(kinds.size==1 && d!=null) { "Give one recognized activity and one duration per phrase." }
            val numeric=d.groupValues[1].toDoubleOrNull() ?: words.getValue(d.groupValues[1]).toDouble()
            val minutes=numeric * if (d.groupValues[2].startsWith("h")) 60 else 1
            require(minutes in 1.0..1440.0 && minutes%1==0.0) { "Enter whole minutes between 1 and 1440." }
            val start=if (joins.getOrNull(index-1) in listOf("while","alongside")) tasks.last().start else tasks.maxOfOrNull { it.end } ?: 0
            require(start+minutes<=1440) { "Plan exceeds the 24 hour limit." }
            tasks += Task(kinds.single(),start,minutes.toInt())
        }
        return tasks
    }
}
