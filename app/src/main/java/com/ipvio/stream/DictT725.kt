package com.ipvio.stream

// T-725: whether the movie is loaded ahead on the storage (technical info of the player).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT725. Called once at app start (see Lang.kt). */
fun loadT725Texts() {
    I18nCore.load(DictT725)
}

internal const val STORE_ON = "Film auf dem Speicher: %1 MB voraus, %2 MB frei"
internal const val STORE_SPACE = "Film auf dem Speicher: aus, nur %1 MB frei"
internal const val STORE_SILENT = "Film auf dem Speicher: aus, der Speicher antwortet nicht"
internal const val STORE_SETTING = "Film auf dem Speicher: in den Einstellungen ausgeschaltet"

/** The line of the technical info, null = no movie. */
object ReserveText {
    fun line(look: Triple<ReserveLook, Long, Long>): String? {
        val free = (look.third / MB).toString()
        return when (look.first) {
            ReserveLook.NONE -> null
            ReserveLook.ON -> Lang.tr(STORE_ON).replace("%1", (look.second / MB).toString()).replace("%2", free)
            ReserveLook.SPACE -> Lang.tr(STORE_SPACE).replace("%1", free)
            ReserveLook.STORAGE -> Lang.tr(STORE_SILENT)
            ReserveLook.SETTING -> Lang.tr(STORE_SETTING)
        }
    }
    private const val MB = 1024L * 1024
}

val DictT725 = """
Film auf dem Speicher: %1 MB voraus, %2 MB frei¦Movie on the storage: %1 MB ahead, %2 MB free¦Depolamadaki film: %1 MB ileride, %2 MB boş¦Film u memoriji uređaja: %1 MB unaprijed, %2 MB slobodno¦Film u pohrani uređaja: %1 MB unaprijed, %2 MB slobodno¦Film u memoriji uređaja: %1 MB unapred, %2 MB slobodno¦Película en el almacenamiento: %1 MB por delante, %2 MB libres¦Film sur le stockage : %1 Mo d'avance, %2 Mo libres¦Film nella memoria: %1 MB in anticipo, %2 MB liberi¦Film op de opslag: %1 MB vooruit, %2 MB vrij¦الفيلم على وحدة التخزين: %1 م.ب مسبقًا، %2 م.ب متاحة¦Film w pamięci urządzenia: %1 MB z wyprzedzeniem, %2 MB wolne¦影片已存入存储：提前 %1 MB，剩余 %2 MB¦Filme no armazenamento: %1 MB adiantados, %2 MB livres¦הסרט באחסון: %1 MB מראש, %2 MB פנויים¦Фільм у сховищі: %1 МБ наперед, %2 МБ вільно
Film auf dem Speicher: aus, nur %1 MB frei¦Movie on the storage: off, only %1 MB free¦Depolamadaki film: kapalı, yalnızca %1 MB boş¦Film u memoriji uređaja: isključeno, slobodno samo %1 MB¦Film u pohrani uređaja: isključeno, slobodno samo %1 MB¦Film u memoriji uređaja: isključeno, slobodno samo %1 MB¦Película en el almacenamiento: desactivado, solo %1 MB libres¦Film sur le stockage : désactivé, seulement %1 Mo libres¦Film nella memoria: disattivato, solo %1 MB liberi¦Film op de opslag: uit, slechts %1 MB vrij¦الفيلم على وحدة التخزين: متوقف، المتاح %1 م.ب فقط¦Film w pamięci urządzenia: wyłączone, tylko %1 MB wolne¦影片存入存储：已关闭，仅剩 %1 MB¦Filme no armazenamento: desativado, só %1 MB livres¦הסרט באחסון: כבוי, רק %1 MB פנויים¦Фільм у сховищі: вимкнено, вільно лише %1 МБ
Film auf dem Speicher: aus, der Speicher antwortet nicht¦Movie on the storage: off, the storage does not respond¦Depolamadaki film: kapalı, depolama yanıt vermiyor¦Film u memoriji uređaja: isključeno, memorija ne odgovara¦Film u pohrani uređaja: isključeno, pohrana ne odgovara¦Film u memoriji uređaja: isključeno, memorija ne odgovara¦Película en el almacenamiento: desactivado, el almacenamiento no responde¦Film sur le stockage : désactivé, le stockage ne répond pas¦Film nella memoria: disattivato, la memoria non risponde¦Film op de opslag: uit, de opslag reageert niet¦الفيلم على وحدة التخزين: متوقف، وحدة التخزين لا تستجيب¦Film w pamięci urządzenia: wyłączone, pamięć nie odpowiada¦影片存入存储：已关闭，存储无响应¦Filme no armazenamento: desativado, o armazenamento não responde¦הסרט באחסון: כבוי, האחסון אינו מגיב¦Фільм у сховищі: вимкнено, сховище не відповідає
Film auf dem Speicher: in den Einstellungen ausgeschaltet¦Movie on the storage: switched off in the settings¦Depolamadaki film: ayarlarda kapatıldı¦Film u memoriji uređaja: isključeno u postavkama¦Film u pohrani uređaja: isključeno u postavkama¦Film u memoriji uređaja: isključeno u podešavanjima¦Película en el almacenamiento: desactivado en los ajustes¦Film sur le stockage : désactivé dans les réglages¦Film nella memoria: disattivato nelle impostazioni¦Film op de opslag: uitgeschakeld in de instellingen¦الفيلم على وحدة التخزين: متوقف في الإعدادات¦Film w pamięci urządzenia: wyłączone w ustawieniach¦影片存入存储：已在设置中关闭¦Filme no armazenamento: desativado nas definições¦הסרט באחסון: כבוי בהגדרות¦Фільм у сховищі: вимкнено в налаштуваннях
"""
