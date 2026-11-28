package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import org.json.JSONArray
import rkr.simplekeyboard.inputmethod.compat.PreferenceManagerCompat

data class EmojiEntry(
    val symbol: String,
    val keywords: String
)

data class EmojiCategory(
    val id: String,
    val icon: String,
    val label: String,
    val items: List<EmojiEntry>
)

object EmojiRepository {
    private const val PREF_RECENT_EMOJIS = "pref_recent_emojis_v1"
    private const val MAX_RECENT = 32

    private fun e(symbol: String, keywords: String = "") = EmojiEntry(symbol, keywords)

    val categories: List<EmojiCategory> = listOf(
        EmojiCategory(
            id = "smileys",
            icon = "😀",
            label = "Smileys",
            items = listOf(
                e("😀", "happy grin smile"), e("😃", "happy smile"), e("😄", "laugh happy"),
                e("😁", "grin"), e("😆", "laugh haha"), e("😅", "sweat relief"),
                e("🤣", "rofl laugh"), e("😂", "joy laugh tears"), e("🙂", "smile"),
                e("🙃", "upside"), e("🫠", "melt"), e("😉", "wink"),
                e("😊", "blush happy"), e("😇", "angel"), e("🥰", "love hearts"),
                e("😍", "heart eyes love"), e("🤩", "star"), e("😘", "kiss love"),
                e("😗", "kiss"), e("☺️", "blush"), e("😚", "kiss"),
                e("😋", "yum"), e("😛", "tongue"), e("😜", "wink tongue"),
                e("🤪", "zany crazy"), e("😝", "tongue"), e("🤑", "money"),
                e("🤗", "hug"), e("🤭", "oops"), e("🤫", "shh quiet"),
                e("🤔", "think"), e("🫡", "salute"), e("🤐", "zip"),
                e("🤨", "skeptic"), e("😐", "neutral"), e("😑", "blank"),
                e("😶", "mute"), e("🫥", "dotted"), e("😏", "smirk"),
                e("😒", "unamused"), e("🙄", "eyeroll"), e("😬", "grimace"),
                e("😮‍💨", "sigh"), e("🤥", "lie"), e("😌", "relieved"),
                e("😔", "pensive sad"), e("😪", "sleepy"), e("🤤", "drool"),
                e("😴", "sleep"), e("😷", "mask"), e("🤒", "sick"),
                e("🤕", "hurt"), e("🤢", "nausea"), e("🤮", "vomit"),
                e("🤧", "sneeze"), e("🥵", "hot"), e("🥶", "cold"),
                e("🥴", "woozy"), e("😵", "dizzy"), e("🤯", "mind blown"),
                e("🤠", "cowboy"), e("🥳", "party celebrate"), e("🥸", "disguise"),
                e("😎", "cool sunglasses"), e("🤓", "nerd"), e("🧐", "monocle"),
                e("😕", "confused"), e("🫤", "meh"), e("😟", "worried"),
                e("🙁", "frown sad"), e("☹️", "sad"), e("😮", "wow"),
                e("😯", "hushed"), e("😲", "astonished"), e("😳", "flushed"),
                e("🥺", "pleading puppy"), e("🥹", "tears"), e("😦", "frown"),
                e("😨", "fear"), e("😰", "anxious"), e("😥", "sad"),
                e("😢", "cry sad"), e("😭", "sob cry"), e("😱", "scream"),
                e("😖", "confounded"), e("😣", "persevere"), e("😞", "disappointed"),
                e("😓", "sweat"), e("😩", "weary"), e("😫", "tired"),
                e("🥱", "yawn"), e("😤", "triumph"), e("😡", "angry mad"),
                e("😠", "angry"), e("🤬", "curse"), e("😈", "devil"),
                e("💀", "skull dead"), e("☠️", "skull"), e("💩", "poop"),
                e("🤡", "clown"), e("👻", "ghost"), e("👽", "alien"),
                e("🤖", "robot")
            )
        ),
        EmojiCategory(
            id = "gestures",
            icon = "👋",
            label = "Gestures",
            items = listOf(
                e("👋", "wave hello hands"), e("🤚", "hand"), e("🖐️", "hand"),
                e("✋", "stop hand"), e("🖖", "spock"), e("🫱", "hand"),
                e("🫲", "hand"), e("👌", "ok hands"), e("🤌", "pinch"),
                e("🤏", "tiny"), e("✌️", "peace victory hands"), e("🤞", "fingers crossed luck"),
                e("🫰", "snap heart"), e("🤟", "love you"), e("🤘", "rock"),
                e("🤙", "call"), e("👈", "left"), e("👉", "right"),
                e("👆", "up"), e("👇", "down"), e("☝️", "point"),
                e("👍", "thumbs up yes good hands"), e("👎", "thumbs down no"), e("✊", "fist"),
                e("👊", "punch"), e("🤛", "fist"), e("🤜", "fist"),
                e("👏", "clap applause hands"), e("🙌", "hooray hands"), e("🫶", "heart hands love"),
                e("👐", "open hands"), e("🤲", "palms"), e("🤝", "handshake deal"),
                e("🙏", "pray thanks please hands"), e("✍️", "write"), e("💅", "nails"),
                e("💪", "muscle strong"), e("👀", "eyes look"), e("🧠", "brain smart"),
                e("🫀", "heart"), e("💋", "kiss"), e("🗣️", "speak")
            )
        ),
        EmojiCategory(
            id = "hearts",
            icon = "❤️",
            label = "Hearts",
            items = listOf(
                e("❤️", "love heart red"), e("🩷", "pink heart love"), e("🧡", "orange heart"),
                e("💛", "yellow heart"), e("💚", "green heart"), e("💙", "blue heart"),
                e("🩵", "light blue heart"), e("💜", "purple heart"), e("🖤", "black heart"),
                e("🤍", "white heart"), e("🤎", "brown heart"), e("💔", "broken heart"),
                e("❤️‍🔥", "fire heart love"), e("❤️‍🩹", "mending heart"), e("❣️", "heart"),
                e("💕", "two hearts love"), e("💞", "revolving hearts"), e("💓", "beating heart"),
                e("💗", "growing heart"), e("💖", "sparkling heart love"), e("💘", "cupid heart"),
                e("💝", "gift heart"), e("✨", "sparkles magic"), e("🔥", "fire lit hot"),
                e("💯", "100 perfect"), e("💥", "boom"), e("💫", "dizzy star"),
                e("🎉", "party celebrate"), e("🎊", "confetti"), e("🎈", "balloon"),
                e("🏆", "trophy win"), e("🥇", "gold first"), e("⭐", "star"),
                e("🌟", "glowing star"), e("⚡", "lightning fast")
            )
        ),
        EmojiCategory(
            id = "animals",
            icon = "🐾",
            label = "Nature",
            items = listOf(
                e("🐶", "dog puppy"), e("🐱", "cat kitty"), e("🐭", "mouse"),
                e("🐹", "hamster"), e("🐰", "bunny rabbit"), e("🦊", "fox"),
                e("🐻", "bear"), e("🐼", "panda"), e("🐨", "koala"),
                e("🐯", "tiger"), e("🦁", "lion"), e("🐮", "cow"),
                e("🐷", "pig"), e("🐸", "frog"), e("🐵", "monkey"),
                e("🙈", "see no evil"), e("🙉", "hear no evil"), e("🙊", "speak no evil"),
                e("🐔", "chicken"), e("🐧", "penguin"), e("🐦", "bird"),
                e("🦆", "duck"), e("🦅", "eagle"), e("🦉", "owl"),
                e("🐝", "bee"), e("🦋", "butterfly"), e("🐢", "turtle"),
                e("🐍", "snake"), e("🐙", "octopus"), e("🐳", "whale"),
                e("🐬", "dolphin"), e("🦈", "shark"), e("🌸", "cherry blossom flower"),
                e("🌹", "rose flower"), e("🌻", "sunflower"), e("🌲", "tree"),
                e("🌿", "herb leaf"), e("🍀", "clover luck"), e("☀️", "sun"),
                e("🌙", "moon"), e("🌈", "rainbow"), e("☁️", "cloud"),
                e("🌧️", "rain"), e("❄️", "snow cold")
            )
        ),
        EmojiCategory(
            id = "food",
            icon = "🍕",
            label = "Food",
            items = listOf(
                e("🍎", "apple food"), e("🍊", "orange food"), e("🍋", "lemon"),
                e("🍌", "banana"), e("🍉", "watermelon"), e("🍇", "grapes"),
                e("🍓", "strawberry"), e("🫐", "blueberry"), e("🍑", "peach"),
                e("🍒", "cherry"), e("🥭", "mango"), e("🍍", "pineapple"),
                e("🥑", "avocado"), e("🍅", "tomato"), e("🥔", "potato"),
                e("🥕", "carrot"), e("🌽", "corn"), e("🌶️", "pepper spicy"),
                e("🥐", "croissant bread"), e("🍞", "bread"), e("🧀", "cheese"),
                e("🥚", "egg"), e("🥞", "pancakes"), e("🥓", "bacon"),
                e("🍔", "burger food"), e("🍟", "fries food"), e("🍕", "pizza food"),
                e("🌭", "hotdog"), e("🌮", "taco food"), e("🌯", "burrito"),
                e("🍜", "ramen noodles food"), e("🍝", "pasta"), e("🍣", "sushi food"),
                e("🍦", "ice cream dessert"), e("🍩", "donut"), e("🍪", "cookie"),
                e("🎂", "cake birthday"), e("🍰", "cake"), e("🍫", "chocolate"),
                e("☕", "coffee drink"), e("🍵", "tea"), e("🧋", "boba tea"),
                e("🍺", "beer drink"), e("🍷", "wine"), e("🥂", "cheers")
            )
        ),
        EmojiCategory(
            id = "travel",
            icon = "🚀",
            label = "Travel",
            items = listOf(
                e("🚗", "car"), e("🚕", "taxi"), e("🚌", "bus"),
                e("🚲", "bike"), e("🛵", "scooter"), e("🚂", "train"),
                e("✈️", "plane flight"), e("🚀", "rocket space"), e("🛸", "ufo"),
                e("⛵", "sailboat"), e("🚢", "ship"), e("🏠", "home house"),
                e("🏢", "office"), e("🏥", "hospital"), e("🏫", "school"),
                e("🏰", "castle"), e("🗽", "liberty"), e("🗼", "tower"),
                e("🗻", "mountain"), e("🏖️", "beach"), e("🏕️", "camping"),
                e("🌍", "earth world"), e("🗺️", "map"), e("🧭", "compass"),
                e("⏰", "alarm clock time"), e("⏱️", "timer"), e("📅", "calendar")
            )
        ),
        EmojiCategory(
            id = "objects",
            icon = "💡",
            label = "Objects",
            items = listOf(
                e("📱", "phone mobile"), e("💻", "laptop computer"), e("⌨️", "keyboard"),
                e("🖥️", "desktop"), e("📷", "camera photo"), e("🎧", "headphones music"),
                e("🎵", "music note"), e("🎶", "music"), e("🎮", "game controller"),
                e("🕹️", "joystick"), e("🎬", "movie"), e("📚", "books study"),
                e("📝", "memo note"), e("✏️", "pencil"), e("📌", "pin"),
                e("📎", "paperclip"), e("🔑", "key"), e("🔒", "lock"),
                e("🔓", "unlock"), e("💡", "idea light"), e("🔋", "battery"),
                e("🔌", "plug"), e("🛠️", "tools"), e("⚙️", "gear settings"),
                e("💰", "money bag"), e("💳", "card"), e("🎁", "gift present"),
                e("📦", "package box"), e("✉️", "mail email"), e("🔔", "bell notification")
            )
        ),
        EmojiCategory(
            id = "symbols",
            icon = "✅",
            label = "Symbols",
            items = listOf(
                e("✅", "check yes done"), e("❌", "no cross cancel"), e("⚠️", "warning"),
                e("❓", "question"), e("❗", "exclamation"), e("⭕", "circle"),
                e("🔴", "red"), e("🟠", "orange"), e("🟡", "yellow"),
                e("🟢", "green"), e("🔵", "blue"), e("🟣", "purple"),
                e("⚫", "black"), e("⚪", "white"), e("➕", "plus"),
                e("➖", "minus"), e("✖️", "multiply"), e("➗", "divide"),
                e("♾️", "infinity"), e("©️", "copyright"), e("®️", "registered"),
                e("™️", "trademark"), e("⬆️", "up"), e("⬇️", "down"),
                e("⬅️", "left"), e("➡️", "right"), e("🔄", "refresh"),
                e("🏁", "flag finish"), e("🚩", "flag"), e("🏳️‍🌈", "pride rainbow")
            )
        ),
        EmojiCategory(
            id = "kaomoji",
            icon = "(ツ)",
            label = "Kaomoji",
            items = listOf(
                e("¯\\_(ツ)_/¯", "kaomoji shrug"),
                e("(╯°□°)╯︵ ┻━┻", "kaomoji table flip angry"),
                e("┬─┬ノ( º _ ºノ)", "kaomoji calm table"),
                e("(✿◠‿◠)", "kaomoji happy cute"),
                e("(づ｡◕‿‿◕｡)づ", "kaomoji hug cute"),
                e("(•‿•)", "kaomoji smile"),
                e("(¬‿¬)", "kaomoji smirk"),
                e("(ಥ﹏ಥ)", "kaomoji cry sad"),
                e("(ง •̀_•́)ง", "kaomoji fight strong"),
                e("(☞ﾟヮﾟ)☞", "kaomoji point cool"),
                e("ʕ•ᴥ•ʔ", "kaomoji bear"),
                e("(づ￣ ³￣)づ", "kaomoji kiss love"),
                e("(ノಠ益ಠ)ノ彡┻━┻", "kaomoji rage"),
                e("(*^▽^*)", "kaomoji happy"),
                e("(T_T)", "kaomoji cry"),
                e("(^_-)-☆", "kaomoji wink")
            )
        )
    )

    val quickFilterTags: List<Pair<String, String>> = listOf(
        "All" to "",
        "Happy" to "happy",
        "Love" to "love",
        "Hands" to "hands",
        "Fire" to "fire",
        "Food" to "food",
        "Kaomoji" to "kaomoji"
    )

    @Volatile
    private var keywordIndex: HashMap<String, List<String>>? = null

    fun invalidateIndex() {
        keywordIndex = null
    }

    fun getCategories(context: Context): List<EmojiCategory> {
        val custom = EmojiDictionaryManager.getCustomEmojis(context)
        if (custom.isEmpty()) return categories
        return listOf(
            EmojiCategory(
                id = "custom",
                icon = "⭐",
                label = "Imported",
                items = custom
            )
        ) + categories
    }

    fun getRecentEmojis(context: Context): List<EmojiEntry> {
        val prefs = PreferenceManagerCompat.getDeviceSharedPreferences(context)
        val raw = prefs.getString(PREF_RECENT_EMOJIS, null)
        if (raw.isNullOrEmpty()) {
            return listOf("😂", "❤️", "👍", "🔥", "😭", "🙏", "✨", "😊", "🎉", "🤔", "😍", "💯")
                .map { e(it, "recent") }
        }
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<EmojiEntry>()
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "")
                if (s.isNotEmpty()) list.add(e(s, "recent"))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordRecentEmoji(context: Context, symbol: String) {
        val prefs = PreferenceManagerCompat.getDeviceSharedPreferences(context)
        val current = getRecentEmojis(context).map { it.symbol }.toMutableList()
        current.remove(symbol)
        current.add(0, symbol)
        while (current.size > MAX_RECENT) {
            current.removeAt(current.lastIndex)
        }
        val arr = JSONArray()
        current.forEach { arr.put(it) }
        prefs.edit().putString(PREF_RECENT_EMOJIS, arr.toString()).apply()
    }

    fun filterByKeyword(context: Context, keyword: String): List<EmojiEntry> {
        val q = keyword.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val seen = HashSet<String>(32)
        val out = ArrayList<EmojiEntry>(32)
        for (entry in EmojiDictionaryManager.getCustomEmojis(context)) {
            if (entry.keywords.contains(q) && seen.add(entry.symbol)) {
                out.add(entry)
            }
        }
        for (cat in categories) {
            for (entry in cat.items) {
                if (entry.keywords.contains(q) && seen.add(entry.symbol)) {
                    out.add(entry)
                }
            }
        }
        return out
    }

    fun findSuggestionsForWord(context: Context, word: String, maxResults: Int = 2): List<String> {
        val q = word.trim().lowercase()
        if (q.length < 2) return emptyList()
        val idx = getOrBuildIndex(context)
        val direct = idx[q] ?: return emptyList()
        return if (direct.size <= maxResults) direct else direct.subList(0, maxResults)
    }

    private fun getOrBuildIndex(context: Context): HashMap<String, List<String>> {
        keywordIndex?.let { return it }
        synchronized(this) {
            keywordIndex?.let { return it }
            val map = HashMap<String, MutableList<String>>(256)
            fun addEntries(items: List<EmojiEntry>) {
                for (entry in items) {
                    if (entry.keywords.isEmpty()) continue
                    val tokens = entry.keywords.split(' ')
                    for (token in tokens) {
                        val kw = token.trim()
                        if (kw.length < 2) continue
                        val list = map.getOrPut(kw) { ArrayList(2) }
                        if (!list.contains(entry.symbol) && list.size < 3) {
                            list.add(entry.symbol)
                        }
                    }
                }
            }
            addEntries(EmojiDictionaryManager.getCustomEmojis(context))
            for (cat in categories) {
                addEntries(cat.items)
            }
            @Suppress("UNCHECKED_CAST")
            val immutable = map as HashMap<String, List<String>>
            keywordIndex = immutable
            return immutable
        }
    }
}
