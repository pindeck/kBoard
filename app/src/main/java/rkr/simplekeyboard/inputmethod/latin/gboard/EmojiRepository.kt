package rkr.simplekeyboard.inputmethod.latin.gboard

import android.content.Context
import org.json.JSONArray
import rkr.simplekeyboard.inputmethod.compat.PreferenceManagerCompat
import java.util.Locale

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
                e("👿", "imp devil"), e("💀", "skull dead"), e("☠️", "skull"),
                e("💩", "poop"), e("🤡", "clown"), e("👹", "ogre"),
                e("👺", "goblin"), e("👻", "ghost"), e("👽", "alien"),
                e("👾", "alien game"), e("🤖", "robot"), e("🙂‍↔️", "head shake no"),
                e("🙂‍↕️", "head nod yes"), e("🫩", "bags under eyes tired exhausted")
            )
        ),
        EmojiCategory(
            id = "people",
            icon = "🧑",
            label = "People",
            items = listOf(
                e("👶", "baby child"), e("👧", "girl child"), e("🧒", "child kid"),
                e("👦", "boy child"), e("👩", "woman"), e("🧑", "person"),
                e("👨", "man"), e("👩‍🦱", "woman curly"), e("🧑‍🦱", "person curly"),
                e("👨‍🦱", "man curly"), e("👩‍🦰", "woman redhead"), e("👱‍♀️", "blonde woman"),
                e("👱‍♂️", "blonde man"), e("👩‍🦳", "woman white hair"), e("👩‍🦲", "woman bald"),
                e("🧔", "beard man"), e("👵", "grandmother older woman"), e("🧓", "older person"),
                e("👴", "grandfather older man"), e("👲", "person hat"), e("👳‍♀️", "woman turban"),
                e("👳‍♂️", "man turban"), e("🧕", "headscarf"), e("👮‍♀️", "police woman"),
                e("👮‍♂️", "police man"), e("👷‍♀️", "worker woman"), e("👷‍♂️", "worker man"),
                e("💂‍♀️", "guard woman"), e("💂‍♂️", "guard man"), e("🕵️", "detective"),
                e("👩‍⚕️", "doctor nurse"), e("🧑‍⚕️", "doctor health"), e("👨‍⚕️", "doctor"),
                e("👩‍🌾", "farmer"), e("👩‍🍳", "chef cook"), e("👩‍🎓", "student graduate"),
                e("👩‍🎤", "singer star"), e("👩‍🏫", "teacher"), e("👩‍🏭", "factory worker"),
                e("👩‍💻", "developer programmer"), e("🧑‍💻", "coder tech"), e("👩‍💼", "office"),
                e("👩‍🔧", "mechanic"), e("👩‍🔬", "scientist"), e("👩‍🎨", "artist"),
                e("👩‍🚒", "firefighter"), e("👩‍✈️", "pilot"), e("👩‍🚀", "astronaut"),
                e("👩‍⚖️", "judge"), e("👰", "bride"), e("🤵", "groom tuxedo"),
                e("👸", "princess"), e("🤴", "prince"), e("🦸", "superhero"),
                e("🦹", "supervillain"), e("🤶", "mrs claus"), e("🎅", "santa"),
                e("🧙", "mage wizard"), e("🧝", "elf"), e("🧛", "vampire"),
                e("🧟", "zombie"), e("🧞", "genie"), e("🧜", "mermaid"),
                e("🧚", "fairy"), e("👼", "angel"), e("🤰", "pregnant"),
                e("🤱", "nursing baby"), e("🙇", "bow sorry"), e("💁", "tipping hand"),
                e("🙋", "raising hand"), e("🧏", "deaf person"), e("🤦", "facepalm"),
                e("🤷", "shrug"), e("🙎", "pouting"), e("🙅", "no gesture"),
                e("🙆", "ok gesture"), e("💆", "massage"), e("💇", "haircut"),
                e("🚶", "walking person"), e("🧍", "standing person"), e("🧎", "kneeling"),
                e("🏃", "running"), e("💃", "woman dancing"), e("🕺", "man dancing"),
                e("👯", "party dancers"), e("🧖", "sauna"), e("🧗", "climbing"),
                e("🧘", "yoga meditate"), e("🛌", "sleeping bed"), e("🧑‍🤝‍🧑", "friends holding hands"),
                e("👭", "women holding hands"), e("👫", "couple"), e("👬", "men holding hands"),
                e("💏", "kiss couple"), e("💑", "couple heart"), e("👨‍👩‍👧", "family"),
                e("👨‍👩‍👧‍👦", "family kids"), e("👥", "people group"), e("👤", "user silhouette"),
                e("🫂", "people hugging"), e("👣", "footprints")
            )
        ),
        EmojiCategory(
            id = "gestures",
            icon = "👋",
            label = "Gestures",
            items = listOf(
                e("👋", "wave hello hands"), e("🤚", "hand"), e("🖐️", "hand"),
                e("✋", "stop hand"), e("🖖", "spock"), e("🫱", "hand"),
                e("🫲", "hand"), e("🫳", "palm down"), e("🫴", "palm up"),
                e("👌", "ok hands"), e("🤌", "pinch"), e("🤏", "tiny"),
                e("✌️", "peace victory hands"), e("🤞", "fingers crossed luck"), e("🫰", "snap heart"),
                e("🤟", "love you"), e("🤘", "rock"), e("🤙", "call"),
                e("👈", "left"), e("👉", "right"), e("👆", "up"),
                e("👇", "down"), e("☝️", "point"), e("🫵", "point you"),
                e("👍", "thumbs up yes good hands"), e("👎", "thumbs down no"), e("✊", "fist"),
                e("👊", "punch"), e("🤛", "fist"), e("🤜", "fist"),
                e("👏", "clap applause hands"), e("🙌", "hooray hands"), e("🫶", "heart hands love"),
                e("👐", "open hands"), e("🤲", "palms"), e("🤝", "handshake deal"),
                e("🙏", "pray thanks please hands"), e("✍️", "write"), e("💅", "nails"),
                e("🤳", "selfie"), e("💪", "muscle strong"), e("🦾", "robot arm"),
                e("🦵", "leg"), e("🦶", "foot"), e("👂", "ear listen"),
                e("👃", "nose"), e("👀", "eyes look"), e("👁️", "eye"),
                e("👅", "tongue"), e("👄", "lips mouth"), e("🧠", "brain smart"),
                e("🫀", "heart"), e("🫁", "lungs"), e("💋", "kiss"),
                e("🗣️", "speak")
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
                e("🩶", "grey heart"), e("🤍", "white heart"), e("🤎", "brown heart"),
                e("💔", "broken heart"), e("❤️‍🔥", "fire heart love"), e("❤️‍🩹", "mending heart"),
                e("❣️", "heart"), e("💕", "two hearts love"), e("💞", "revolving hearts"),
                e("💓", "beating heart"), e("💗", "growing heart"), e("💖", "sparkling heart love"),
                e("💘", "cupid heart"), e("💝", "gift heart"), e("💟", "heart decoration"),
                e("✨", "sparkles magic"), e("🔥", "fire lit hot"), e("💯", "100 perfect"),
                e("💥", "boom"), e("💫", "dizzy star"), e("💦", "sweat drops"),
                e("💨", "dash"), e("💬", "speech bubble"), e("💭", "thought bubble"),
                e("💤", "zzz sleep"), e("⭐", "star"), e("🌟", "glowing star"),
                e("⚡", "lightning fast")
            )
        ),
        EmojiCategory(
            id = "animals",
            icon = "🐾",
            label = "Nature",
            items = listOf(
                e("🐶", "dog puppy"), e("🐱", "cat kitty"), e("🐭", "mouse"),
                e("🐹", "hamster"), e("🐰", "bunny rabbit"), e("🦊", "fox"),
                e("🐻", "bear"), e("🐼", "panda"), e("🐻‍❄️", "polar bear"),
                e("🐨", "koala"), e("🐯", "tiger"), e("🦁", "lion"),
                e("🐮", "cow"), e("🐷", "pig"), e("🐸", "frog"),
                e("🐵", "monkey"), e("🙈", "see no evil"), e("🙉", "hear no evil"),
                e("🙊", "speak no evil"), e("🐔", "chicken"), e("🐧", "penguin"),
                e("🐦", "bird"), e("🐤", "chick"), e("🦆", "duck"),
                e("🦅", "eagle"), e("🦉", "owl"), e("🦇", "bat"),
                e("🐺", "wolf"), e("🐴", "horse"), e("🦄", "unicorn"),
                e("🐝", "bee"), e("🐛", "bug"), e("🦋", "butterfly"),
                e("🐌", "snail"), e("🐞", "ladybug"), e("🐢", "turtle"),
                e("🐍", "snake"), e("🦎", "lizard"), e("🐙", "octopus"),
                e("🦑", "squid"), e("🦀", "crab"), e("🐠", "fish"),
                e("🐟", "fish"), e("🐳", "whale"), e("🐬", "dolphin"),
                e("🦈", "shark"), e("🐊", "crocodile"), e("🐘", "elephant"),
                e("🦒", "giraffe"), e("🐪", "camel"), e("🦘", "kangaroo"),
                e("🌸", "cherry blossom flower"), e("💐", "bouquet"), e("🌹", "rose flower"),
                e("🌺", "hibiscus"), e("🌻", "sunflower"), e("🌼", "blossom"),
                e("🌷", "tulip"), e("🌱", "seedling"), e("🌲", "tree"),
                e("🌳", "tree"), e("🌴", "palm tree"), e("🌵", "cactus"),
                e("🌿", "herb leaf"), e("🍀", "clover luck"), e("🍁", "maple leaf"),
                e("☀️", "sun"), e("🌤️", "partly sunny"), e("⛅", "cloudy"),
                e("🌙", "moon"), e("🌈", "rainbow"), e("☁️", "cloud"),
                e("🌧️", "rain"), e("⛈️", "thunderstorm"), e("❄️", "snow cold"),
                e("🌊", "ocean wave"), e("🐦‍🔥", "phoenix fire bird"), e("🪾", "leafless tree winter")
            )
        ),
        EmojiCategory(
            id = "food",
            icon = "🍕",
            label = "Food",
            items = listOf(
                e("🍎", "apple food"), e("🍏", "green apple"), e("🍐", "pear"),
                e("🍊", "orange food"), e("🍋", "lemon"), e("🍌", "banana"),
                e("🍉", "watermelon"), e("🍇", "grapes"), e("🍓", "strawberry"),
                e("🫐", "blueberry"), e("🍈", "melon"), e("🍒", "cherry"),
                e("🍑", "peach"), e("🥭", "mango"), e("🍍", "pineapple"),
                e("🥥", "coconut"), e("🥝", "kiwi"), e("🍅", "tomato"),
                e("🥑", "avocado"), e("🍆", "eggplant"), e("🥔", "potato"),
                e("🥕", "carrot"), e("🌽", "corn"), e("🌶️", "pepper spicy"),
                e("🥒", "cucumber"), e("🥬", "greens"), e("🥦", "broccoli"),
                e("🧄", "garlic"), e("🧅", "onion"), e("🍄", "mushroom"),
                e("🥐", "croissant bread"), e("🥖", "baguette"), e("🍞", "bread"),
                e("🥨", "pretzel"), e("🧀", "cheese"), e("🥚", "egg"),
                e("🍳", "cooking egg"), e("🥞", "pancakes"), e("🧇", "waffle"),
                e("🥓", "bacon"), e("🥩", "steak meat"), e("🍗", "chicken"),
                e("🍖", "meat"), e("🍔", "burger food"), e("🍟", "fries food"),
                e("🍕", "pizza food"), e("🌭", "hotdog"), e("🥪", "sandwich"),
                e("🌮", "taco food"), e("🌯", "burrito"), e("🥗", "salad"),
                e("🍝", "pasta"), e("🍜", "ramen noodles food"), e("🍲", "soup"),
                e("🍛", "curry"), e("🍣", "sushi food"), e("🍱", "bento"),
                e("🥟", "dumpling"), e("🍤", "shrimp"), e("🍙", "rice ball"),
                e("🍚", "rice"), e("🍦", "ice cream dessert"), e("🍧", "shaved ice"),
                e("🍨", "ice cream"), e("🍩", "donut"), e("🍪", "cookie"),
                e("🎂", "cake birthday"), e("🍰", "cake"), e("🧁", "cupcake"),
                e("🥧", "pie"), e("🍫", "chocolate"), e("🍬", "candy"),
                e("🍭", "lollipop"), e("🍯", "honey"), e("🥛", "milk"),
                e("☕", "coffee drink"), e("🫖", "teapot"), e("🍵", "tea"),
                e("🧃", "juice"), e("🥤", "soda cup"), e("🧋", "boba tea"),
                e("🍺", "beer drink"), e("🍻", "beers cheers"), e("🍷", "wine"),
                e("🥂", "cheers"), e("🍸", "cocktail"), e("🍋‍🟩", "lime citrus fruit"),
                e("🍄‍🟫", "brown mushroom"), e("🫜", "root vegetable turnip")
            )
        ),
        EmojiCategory(
            id = "activities",
            icon = "⚽",
            label = "Activities",
            items = listOf(
                e("⚽", "soccer football sport"), e("🏀", "basketball sport"), e("🏈", "football"),
                e("⚾", "baseball"), e("🥎", "softball"), e("🎾", "tennis"),
                e("🏐", "volleyball"), e("🏉", "rugby"), e("🥏", "frisbee"),
                e("🎱", "pool billiards"), e("🪀", "yoyo"), e("🏓", "ping pong"),
                e("🏸", "badminton"), e("🏒", "hockey"), e("🏑", "field hockey"),
                e("🥍", "lacrosse"), e("🏏", "cricket"), e("🪃", "boomerang"),
                e("🥅", "goal"), e("⛳", "golf"), e("🪁", "kite"),
                e("🏹", "archery"), e("🎣", "fishing"), e("🤿", "diving"),
                e("🥊", "boxing"), e("🥋", "martial arts"), e("🎽", "running shirt"),
                e("🛹", "skateboard"), e("🛼", "roller skate"), e("🛷", "sled"),
                e("⛸️", "ice skate"), e("🥌", "curling"), e("🎿", "ski"),
                e("🏋️", "weights gym"), e("🤼", "wrestling"), e("🤸", "gymnastics"),
                e("🏄", "surfing"), e("🏊", "swimming"), e("🚴", "cycling"),
                e("🏆", "trophy win"), e("🥇", "gold medal first"), e("🥈", "silver medal"),
                e("🥉", "bronze medal"), e("🏅", "medal"), e("🎖️", "military medal"),
                e("🎉", "party celebrate"), e("🎊", "confetti"), e("🎈", "balloon"),
                e("🎂", "birthday party"), e("🎀", "ribbon"), e("🎁", "gift present"),
                e("🎫", "ticket"), e("🎟️", "tickets"), e("🎪", "circus"),
                e("🤹", "juggling"), e("🎭", "theater"), e("🩰", "ballet"),
                e("🎨", "art paint"), e("🎬", "movie film"), e("🎤", "microphone sing"),
                e("🎧", "headphones music"), e("🎼", "music score"), e("🎹", "piano"),
                e("🥁", "drums"), e("🎷", "sax"), e("🎺", "trumpet"),
                e("🎸", "guitar"), e("🎻", "violin"), e("🎲", "dice game"),
                e("♟️", "chess"), e("🎯", "target darts"), e("🎳", "bowling"),
                e("🎮", "game controller"), e("🎰", "slot machine"), e("🧩", "puzzle")
            )
        ),
        EmojiCategory(
            id = "travel",
            icon = "🚀",
            label = "Travel",
            items = listOf(
                e("🚗", "car"), e("🚕", "taxi"), e("🚙", "suv"),
                e("🚌", "bus"), e("🚎", "trolleybus"), e("🏎️", "race car"),
                e("🚓", "police car"), e("🚑", "ambulance"), e("🚒", "fire truck"),
                e("🚐", "minibus"), e("🚚", "truck"), e("🚲", "bike"),
                e("🛵", "scooter"), e("🏍️", "motorcycle"), e("🚂", "train"),
                e("🚆", "train"), e("🚇", "metro subway"), e("✈️", "plane flight"),
                e("🛫", "departure"), e("🛬", "arrival"), e("🚁", "helicopter"),
                e("🚀", "rocket space"), e("🛸", "ufo"), e("⛵", "sailboat"),
                e("🚤", "speedboat"), e("🚢", "ship"), e("🏠", "home house"),
                e("🏡", "house garden"), e("🏢", "office"), e("🏥", "hospital"),
                e("🏦", "bank"), e("🏨", "hotel"), e("🏫", "school"),
                e("🏰", "castle"), e("🗽", "liberty"), e("🗼", "tower"),
                e("🌋", "volcano"), e("🗻", "mountain"), e("🏔️", "snow mountain"),
                e("🏖️", "beach"), e("🏝️", "island"), e("🏜️", "desert"),
                e("🏕️", "camping"), e("🏙️", "cityscape"), e("🌅", "sunrise"),
                e("🌄", "sunset"), e("🌃", "night city"), e("🌍", "earth world"),
                e("🌎", "earth americas"), e("🌏", "earth asia"), e("🗺️", "map"),
                e("🧭", "compass"), e("⛽", "fuel"), e("🚦", "traffic light"),
                e("⏰", "alarm clock time"), e("⏱️", "timer"), e("📅", "calendar")
            )
        ),
        EmojiCategory(
            id = "objects",
            icon = "💡",
            label = "Objects",
            items = listOf(
                e("⌚", "watch time"), e("📱", "phone mobile"), e("📲", "phone call"),
                e("💻", "laptop computer"), e("⌨️", "keyboard"), e("🖥️", "desktop"),
                e("🖨️", "printer"), e("🖱️", "mouse"), e("📷", "camera photo"),
                e("📸", "camera flash"), e("📹", "video camera"), e("🎥", "movie camera"),
                e("📺", "tv television"), e("📻", "radio"), e("🎙️", "mic"),
                e("🎧", "headphones music"), e("🎵", "music note"), e("🎶", "music"),
                e("💿", "cd disc"), e("💾", "save floppy"), e("📚", "books study"),
                e("📖", "book read"), e("📓", "notebook"), e("📝", "memo note"),
                e("✏️", "pencil"), e("🖊️", "pen"), e("📌", "pin"),
                e("📍", "location pin"), e("📎", "paperclip"), e("✂️", "scissors cut"),
                e("🔑", "key"), e("🗝️", "old key"), e("🔒", "lock"),
                e("🔓", "unlock"), e("💡", "idea light"), e("🔦", "flashlight"),
                e("🕯️", "candle"), e("🔋", "battery"), e("🔌", "plug"),
                e("🔧", "wrench"), e("🔨", "hammer"), e("🛠️", "tools"),
                e("⚙️", "gear settings"), e("🧲", "magnet"), e("🧪", "science tube"),
                e("💊", "pill medicine"), e("🩹", "bandage"), e("🩺", "stethoscope"),
                e("💰", "money bag"), e("💵", "dollar money"), e("💳", "card"),
                e("🧾", "receipt"), e("📦", "package box"), e("✉️", "mail email"),
                e("📩", "inbox"), e("📤", "outbox"), e("🗑️", "trash delete"),
                e("🔔", "bell notification"), e("🔕", "mute"), e("🔒", "security"),
                e("⛓️‍💥", "broken chain freedom"), e("🫆", "fingerprint"), e("🪉", "harp music"),
                e("🪏", "shovel dig"), e("🫟", "splatter paint")
            )
        ),
        EmojiCategory(
            id = "symbols",
            icon = "✅",
            label = "Symbols",
            items = listOf(
                e("✅", "check yes done"), e("☑️", "checkbox"), e("✔️", "check"),
                e("❌", "no cross cancel"), e("❎", "cross"), e("⚠️", "warning"),
                e("🚫", "prohibited no"), e("❓", "question"), e("❔", "question"),
                e("❗", "exclamation"), e("❕", "exclamation"), e("‼️", "bangbang"),
                e("⁉️", "interrobang"), e("⭕", "circle"), e("🔴", "red"),
                e("🟠", "orange"), e("🟡", "yellow"), e("🟢", "green"),
                e("🔵", "blue"), e("🟣", "purple"), e("🟤", "brown"),
                e("⚫", "black"), e("⚪", "white"), e("🟥", "red square"),
                e("🟧", "orange square"), e("🟨", "yellow square"), e("🟩", "green square"),
                e("🟦", "blue square"), e("🟪", "purple square"), e("➕", "plus"),
                e("➖", "minus"), e("✖️", "multiply"), e("➗", "divide"),
                e("🟰", "equals"), e("♾️", "infinity"), e("©️", "copyright"),
                e("®️", "registered"), e("™️", "trademark"), e("⬆️", "up"),
                e("⬇️", "down"), e("⬅️", "left"), e("➡️", "right"),
                e("↗️", "up right"), e("↘️", "down right"), e("↙️", "down left"),
                e("↖️", "up left"), e("↕️", "up down"), e("↔️", "left right"),
                e("🔄", "refresh"), e("🔁", "repeat"), e("🔀", "shuffle"),
                e("▶️", "play"), e("⏸️", "pause"), e("⏹️", "stop"),
                e("🔊", "volume loud"), e("🔇", "mute"), e("1️⃣", "one"),
                e("2️⃣", "two"), e("3️⃣", "three"), e("#️⃣", "hash")
            )
        ),
        EmojiCategory(
            id = "flags",
            icon = "🏁",
            label = "Flags",
            items = listOf(
                e("🏁", "flag finish"), e("🚩", "flag red"), e("🎌", "crossed flags"),
                e("🏴", "black flag"), e("🏳️", "white flag"), e("🏳️‍🌈", "pride rainbow"),
                e("🏳️‍⚧️", "transgender flag"), e("🏴‍☠️", "pirate flag"),
                e("🇺🇸", "usa united states flag"), e("🇬🇧", "uk britain flag"),
                e("🇨🇦", "canada flag"), e("🇦🇺", "australia flag"),
                e("🇮🇩", "indonesia flag"), e("🇲🇾", "malaysia flag"),
                e("🇸🇬", "singapore flag"), e("🇵🇭", "philippines flag"),
                e("🇹🇭", "thailand flag"), e("🇻🇳", "vietnam flag"),
                e("🇯🇵", "japan flag"), e("🇰🇷", "korea flag"),
                e("🇨🇳", "china flag"), e("🇹🇼", "taiwan flag"),
                e("🇭🇰", "hong kong flag"), e("🇮🇳", "india flag"),
                e("🇵🇰", "pakistan flag"), e("🇧🇩", "bangladesh flag"),
                e("🇫🇷", "france flag"), e("🇩🇪", "germany flag"),
                e("🇮🇹", "italy flag"), e("🇪🇸", "spain flag"),
                e("🇵🇹", "portugal flag"), e("🇳🇱", "netherlands flag"),
                e("🇧🇪", "belgium flag"), e("🇨🇭", "switzerland flag"),
                e("🇦🇹", "austria flag"), e("🇸🇪", "sweden flag"),
                e("🇳🇴", "norway flag"), e("🇩🇰", "denmark flag"),
                e("🇫🇮", "finland flag"), e("🇮🇪", "ireland flag"),
                e("🇵🇱", "poland flag"), e("🇺🇦", "ukraine flag"),
                e("🇷🇺", "russia flag"), e("🇬🇷", "greece flag"),
                e("🇹🇷", "turkey flag"), e("🇸🇦", "saudi arabia flag"),
                e("🇦🇪", "uae emirates flag"), e("🇪🇬", "egypt flag"),
                e("🇮🇱", "israel flag"), e("🇿🇦", "south africa flag"),
                e("🇳🇬", "nigeria flag"), e("🇰🇪", "kenya flag"),
                e("🇧🇷", "brazil flag"), e("🇦🇷", "argentina flag"),
                e("🇲🇽", "mexico flag"), e("🇨🇴", "colombia flag"),
                e("🇨🇱", "chile flag"), e("🇵🇪", "peru flag"),
                e("🇳🇿", "new zealand flag"), e("🇳🇵", "nepal flag"), e("🇨🇶", "sark flag")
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

    @Volatile
    private var keywordIndex: HashMap<String, List<String>>? = null

    @Volatile
    private var fontCategoriesCache: List<EmojiCategory>? = null

    fun invalidateIndex() {
        keywordIndex = null
        fontCategoriesCache = null
    }

    fun trimMemory() {
        invalidateIndex()
    }

    fun getCategories(context: Context): List<EmojiCategory> {
        val baseResolved = fontCategoriesCache ?: synchronized(this) {
            fontCategoriesCache ?: FontEmojiScanner.buildFontAwareCategories(categories).also {
                fontCategoriesCache = it
            }
        }
        val custom = EmojiDictionaryManager.getCustomEmojis(context)
        if (custom.isEmpty()) return baseResolved
        return listOf(
            EmojiCategory(
                id = "custom",
                icon = "⭐",
                label = "Imported",
                items = custom
            )
        ) + baseResolved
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

    fun findSuggestionsForWord(context: Context, word: String, maxResults: Int = 2): List<String> {
        val q = word.trim().lowercase(Locale.ROOT)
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
            for (cat in getCategories(context)) {
                addEntries(cat.items)
            }
            @Suppress("UNCHECKED_CAST")
            val immutable = map as HashMap<String, List<String>>
            keywordIndex = immutable
            return immutable
        }
    }
}
