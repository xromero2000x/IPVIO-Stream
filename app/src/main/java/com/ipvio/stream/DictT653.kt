package com.ipvio.stream

// T-653: movies and episodes whose file cannot jump (PlayerScreen).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT653. Called once at app start (see Lang.kt). */
fun loadT653Texts() {
    I18nCore.load(DictT653)
}

internal const val NO_JUMP = "In dieser Datei kann man nicht springen"
internal const val NO_RESUME = "In dieser Datei kann man nicht springen. Sie beginnt von vorn, deine Stelle bleibt gespeichert."

val DictT653 = """
In dieser Datei kann man nicht springen¦This file does not allow jumping¦Bu dosyada ileri veya geri atlanamaz¦U ovoj datoteci nije moguće preskakanje¦U ovoj datoteci nije moguće preskakanje¦U ovoj datoteci nije moguće premotavanje¦En este archivo no se puede avanzar ni retroceder¦Ce fichier ne permet pas d’avancer ni de reculer¦In questo file non è possibile andare avanti o indietro¦In dit bestand kun je niet vooruit- of terugspringen¦لا يمكن التقديم أو الترجيع في هذا الملف¦W tym pliku nie można przewijać¦此文件不支持快进或快退¦Este ficheiro não permite avançar nem recuar¦אי אפשר לדלג בקובץ הזה¦У цьому файлі не можна перемотувати
In dieser Datei kann man nicht springen. Sie beginnt von vorn, deine Stelle bleibt gespeichert.¦This file does not allow jumping. It starts from the beginning, your place stays saved.¦Bu dosyada ileri veya geri atlanamaz. Baştan başlar, kaldığın yer kayıtlı kalır.¦U ovoj datoteci nije moguće preskakanje. Počinje od početka, tvoje mjesto ostaje sačuvano.¦U ovoj datoteci nije moguće preskakanje. Počinje od početka, tvoje mjesto ostaje spremljeno.¦U ovoj datoteci nije moguće premotavanje. Počinje od početka, tvoje mesto ostaje sačuvano.¦En este archivo no se puede avanzar ni retroceder. Empieza desde el principio y tu posición sigue guardada.¦Ce fichier ne permet pas d’avancer ni de reculer. Il reprend au début, votre position reste enregistrée.¦In questo file non è possibile andare avanti o indietro. Parte dall’inizio, la tua posizione resta salvata.¦In dit bestand kun je niet vooruit- of terugspringen. Het begint bij het begin, je plek blijft bewaard.¦لا يمكن التقديم أو الترجيع في هذا الملف. يبدأ من البداية ويبقى موضعك محفوظًا.¦W tym pliku nie można przewijać. Zaczyna się od początku, a Twoje miejsce pozostaje zapisane.¦此文件不支持快进或快退。将从头开始播放，您的观看位置仍会保留。¦Este ficheiro não permite avançar nem recuar. Começa do início e a tua posição fica guardada.¦אי אפשר לדלג בקובץ הזה. הוא מתחיל מההתחלה, והמקום שלך נשמר.¦У цьому файлі не можна перемотувати. Він починається спочатку, ваше місце залишається збереженим.
"""
