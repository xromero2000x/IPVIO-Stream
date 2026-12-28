package com.ipvio.stream

// T-646: a server that cannot jump inside a movie (StallDataLogic).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT646. Called once at app start (see Lang.kt). */
fun loadT646Texts() {
    I18nCore.load(DictT646)
}

/** Shown while the server sends the part before the target; [percent] of it has arrived. */
internal fun playerSkipText(percent: Int): String = "Der Server kann nicht springen und lädt den Titel von vorn … $percent %"

val DictT646 = """
Der Server kann nicht springen und lädt den Titel von vorn … {#0} %¦The server cannot jump and loads the title from the start … {#0} %¦Sunucu atlayamıyor, içeriği baştan yüklüyor … {#0} %¦Server ne može preskakati i učitava naslov od početka … {#0} %¦Poslužitelj ne može preskakati i učitava naslov od početka … {#0} %¦Server ne može da preskače i učitava naslov od početka … {#0} %¦El servidor no puede saltar y carga el título desde el principio … {#0} %¦Le serveur ne peut pas avancer directement et charge le titre depuis le début … {#0} %¦Il server non può saltare e carica il titolo dall’inizio … {#0} %¦De server kan niet springen en laadt de titel vanaf het begin … {#0} %¦لا يستطيع الخادم الانتقال مباشرة ويحمّل العنوان من البداية … {#0} %¦Serwer nie potrafi przeskakiwać i ładuje tytuł od początku … {#0} %¦服务器不支持跳转，正在从头加载 … {#0} %¦O servidor não consegue pular e carrega o título desde o início … {#0} %¦השרת לא יכול לדלג וטוען את התוכן מההתחלה … {#0} %¦Сервер не вміє перемотувати й завантажує відео з початку … {#0} %
"""
