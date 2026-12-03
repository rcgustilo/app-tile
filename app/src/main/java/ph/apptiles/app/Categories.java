package ph.apptiles.app;

import android.content.pm.ApplicationInfo;

import java.util.Locale;

/** Decides which category an app belongs to. */
final class Categories {

    static final String COMMUNICATION = "Communication";
    static final String SOCIAL = "Social";
    static final String INTERNET = "Internet";
    static final String FINANCE = "Finance";
    static final String SHOPPING = "Shopping";
    static final String FOOD = "Food & Delivery";
    static final String TRAVEL = "Travel & Maps";
    static final String PHOTOS = "Photos & Camera";
    static final String VIDEO = "Video";
    static final String MUSIC = "Music & Audio";
    static final String GAMES = "Games";
    static final String NEWS = "News & Reading";
    static final String PRODUCTIVITY = "Productivity";
    static final String EDUCATION = "Education";
    static final String HEALTH = "Health & Fitness";
    static final String TOOLS = "Tools";
    static final String SYSTEM = "System";
    static final String OTHER = "Other";

    /** Display order on screen. */
    static final String[] ORDER = {
            COMMUNICATION, SOCIAL, INTERNET, FINANCE, SHOPPING, FOOD, TRAVEL,
            PHOTOS, VIDEO, MUSIC, GAMES, NEWS, PRODUCTIVITY, EDUCATION, HEALTH,
            TOOLS, SYSTEM, OTHER
    };

    /** Keyword rules, checked in order against "packagename label" (lower case). First match wins. */
    private static final String[][] RULES = {
            // App stores first, so "Play Store" isn't filed under Shopping
            {TOOLS, "com.android.vending", "galaxy store", "samsungapps"},
            // Photos & camera
            {PHOTOS, "camera", "gallery", "gallery3d", "photos", "snapseed", "lightroom", "picsart",
                    "com.canva", "capcut", "vsco", "photo editor", "photoeditor", "meitu", "lens"},
            // Communication
            {COMMUNICATION, "messaging", "messenger", "com.facebook.orca", "viber", "telegram",
                    "whatsapp", "signal", "dialer", "contacts", "phone", "gmail", "email", "mail",
                    "outlook", "zoom", "meet", "teams", "skype", "discord", "line.android",
                    "kakao", "wechat", "slack", "sms"},
            // Social
            {SOCIAL, "facebook", "instagram", "tiktok", "musically", "com.ss.android.ugc", "twitter",
                    "threads", "reddit", "linkedin", "pinterest", "snapchat",
                    "tumblr", "bluesky", "lemon8"},
            // Finance (incl. Philippine banks and e-wallets)
            {FINANCE, "gcash", "globe.gcash", "paymaya", "maya", "bpi", "bdo", "unionbank",
                    "metrobank", "landbank", "securitybank", "rcbc", "pnb", "chinabank", "seabank",
                    "gotyme", "tonik", "cimb", "eastwest", "psbank", "coins.ph", "coins",
                    "paypal", "wallet", "bank", "pay", "finance", "invest", "stock", "crypto",
                    "binance", "col financial", "gsis", "sss", "pagibig", "philhealth", "bir"},
            // Shopping
            {SHOPPING, "shopee", "lazada", "amazon", "zalora", "temu", "shein", "aliexpress",
                    "ebay", "carousell", "shop", "store", "mall", "sm malls", "puregold", "robinsons"},
            // Food & delivery
            {FOOD, "foodpanda", "grabfood", "jollibee", "mcdo", "mcdonald", "starbucks",
                    "lalamove", "food", "recipe", "kitchen", "pizza", "delivery"},
            // Travel & maps
            {TRAVEL, "maps", "waze", "grab", "angkas", "joyride", "uber", "move it", "moveit",
                    "airasia", "cebupacific", "cebu pacific", "philippineairlines", "pal",
                    "booking", "agoda", "airbnb", "klook", "traveloka", "trip", "flight",
                    "beep", "autosweep", "easytrip", "rfid", "transit", "sakay", "navigation", "gps"},
            // Video
            {VIDEO, "youtube", "netflix", "primevideo", "disney", "hbo", "viu",
                    "iwant", "vivamax", "iqiyi", "wetv", "video", "vlc", "mxtech", "player", "tv"},
            // Music & audio
            {MUSIC, "spotify", "music", "deezer", "soundcloud", "podcast", "audible", "radio",
                    "shazam", "audio", "recorder", "voice"},
            // News & reading
            {NEWS, "news", "inquirer", "rappler", "gma", "abs-cbn", "abscbn", "philstar",
                    "manilabulletin", "kindle", "books", "reader", "wattpad", "medium", "scribd",
                    "magazine"},
            // Education
            {EDUCATION, "classroom", "duolingo", "canvas", "moodle", "blackboard", "coursera",
                    "udemy", "khan", "edu", "dictionary", "translate", "anki", "brainly",
                    "steps", "learn", "school", "study", "quiz", "nihongo", "mandarin"},
            // Health & fitness
            {HEALTH, "health", "fitness", "fit", "strava", "workout", "step", "sleep",
                    "medical", "doctor", "pharmacy", "mercury", "watsons", "yoga", "run"},
            // Productivity
            {PRODUCTIVITY, "docs", "sheets", "slides", "drive", "office", "word", "excel",
                    "powerpoint", "onenote", "notion", "evernote", "keep", "notes", "calendar",
                    "todo", "tasks", "trello", "dropbox", "onedrive", "acrobat", "pdf",
                    "scanner", "camscanner", "claude", "chatgpt", "gemini", "copilot", "github"},
            // Internet
            {INTERNET, "chrome", "browser", "sbrowser", "firefox", "opera", "brave", "edge",
                    "duckduckgo", "internet"},
            // Tools
            {TOOLS, "calculator", "clock", "alarm", "weather", "flashlight", "torch", "myfiles",
                    "files", "file manager", "filemanager", "vpn", "authenticator", "password",
                    "qr", "barcode", "compass", "measure", "remote", "smartthings", "wear",
                    "galaxy wearable", "speedtest", "battery", "cleaner", "keyboard"},
            // Games
            {GAMES, "game", "games", "mobile legends", "mobilelegends", "moonton", "pubg",
                    "codm", "genshin", "roblox", "minecraft", "clash", "candy", "puzzle",
                    "chess", "solitaire", "sudoku", "toss", "roulette"},
    };

    private Categories() {}

    static String resolve(String packageName, String label, ApplicationInfo info) {
        String hay = (packageName + " " + label).toLowerCase(Locale.ROOT);

        for (String[] rule : RULES) {
            for (int i = 1; i < rule.length; i++) {
                if (matches(hay, rule[i])) return rule[0];
            }
        }

        // Fall back on the category the developer declared (Android 8+).
        if (info != null) {
            switch (info.category) {
                case ApplicationInfo.CATEGORY_GAME: return GAMES;
                case ApplicationInfo.CATEGORY_AUDIO: return MUSIC;
                case ApplicationInfo.CATEGORY_VIDEO: return VIDEO;
                case ApplicationInfo.CATEGORY_IMAGE: return PHOTOS;
                case ApplicationInfo.CATEGORY_SOCIAL: return SOCIAL;
                case ApplicationInfo.CATEGORY_NEWS: return NEWS;
                case ApplicationInfo.CATEGORY_MAPS: return TRAVEL;
                case ApplicationInfo.CATEGORY_PRODUCTIVITY: return PRODUCTIVITY;
                default: break;
            }
            if ((info.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    || (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                return SYSTEM;
            }
        }
        return OTHER;
    }

    /**
     * Short keywords (4 letters or fewer, like "pay", "fit", "tv") must match a whole word
     * or package segment, so "pay" doesn't match "display" and "tv" doesn't match "netv".
     */
    private static boolean matches(String hay, String key) {
        if (key.length() > 4 || key.contains(" ") || key.contains(".")) return hay.contains(key);
        int from = 0;
        while (true) {
            int i = hay.indexOf(key, from);
            if (i < 0) return false;
            int end = i + key.length();
            boolean startOk = i == 0 || !Character.isLetterOrDigit(hay.charAt(i - 1));
            boolean endOk = end == hay.length() || !Character.isLetterOrDigit(hay.charAt(end));
            if (startOk && endOk) return true;
            from = i + 1;
        }
    }
}
