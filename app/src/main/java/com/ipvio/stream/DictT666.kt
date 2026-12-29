package com.ipvio.stream

// T-666: the picture of a channel is too heavy (PlayerScreen). T-670: names of audio tracks (PlayerLogic).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT666. Called once at app start (see Lang.kt). */
fun loadT666Texts() {
    I18nCore.load(DictT666)
}

internal const val CHANNEL_SLOW = "Das Bild dieses Senders ist zu schwer für dieses Gerät. Eine kleinere Qualität gibt es nicht."
internal const val CHANNEL_SLOW_SMALLER = "Das Bild dieses Senders ist zu schwer für dieses Gerät. Im Menü des Players gibt es eine kleinere Qualität."
internal const val TRACK_ORIGINAL = "Originalversion"
internal const val TRACK_DESCRIBED = "Audiodeskription"

val DictT666 = """
Das Bild dieses Senders ist zu schwer für dieses Gerät. Eine kleinere Qualität gibt es nicht.¦The picture of this channel is too heavy for this device. There is no smaller quality.¦Bu kanalın görüntüsü bu cihaz için çok ağır. Daha düşük bir kalite yok.¦Slika ovog kanala je prezahtjevna za ovaj uređaj. Manji kvalitet ne postoji.¦Slika ovog kanala prezahtjevna je za ovaj uređaj. Manja kvaliteta ne postoji.¦Slika ovog kanala je prezahtevna za ovaj uređaj. Manji kvalitet ne postoji.¦La imagen de este canal es demasiado pesada para este dispositivo. No hay una calidad inferior.¦L’image de cette chaîne est trop lourde pour cet appareil. Il n’existe pas de qualité inférieure.¦L’immagine di questo canale è troppo pesante per questo dispositivo. Non esiste una qualità inferiore.¦Het beeld van deze zender is te zwaar voor dit apparaat. Er is geen lagere kwaliteit.¦صورة هذه القناة ثقيلة جدًا على هذا الجهاز. لا توجد جودة أقل.¦Obraz tego kanału jest zbyt wymagający dla tego urządzenia. Nie ma niższej jakości.¦该频道的画面对此设备来说负担过重。没有更低的画质。¦A imagem deste canal é pesada demais para este dispositivo. Não há qualidade inferior.¦התמונה של הערוץ הזה כבדה מדי למכשיר הזה. אין איכות נמוכה יותר.¦Зображення цього каналу заважке для цього пристрою. Нижчої якості немає.
Das Bild dieses Senders ist zu schwer für dieses Gerät. Im Menü des Players gibt es eine kleinere Qualität.¦The picture of this channel is too heavy for this device. The player menu has a smaller quality.¦Bu kanalın görüntüsü bu cihaz için çok ağır. Oynatıcı menüsünde daha düşük bir kalite var.¦Slika ovog kanala je prezahtjevna za ovaj uređaj. U meniju playera postoji manji kvalitet.¦Slika ovog kanala prezahtjevna je za ovaj uređaj. U izborniku playera postoji manja kvaliteta.¦Slika ovog kanala je prezahtevna za ovaj uređaj. U meniju plejera postoji manji kvalitet.¦La imagen de este canal es demasiado pesada para este dispositivo. En el menú del reproductor hay una calidad inferior.¦L’image de cette chaîne est trop lourde pour cet appareil. Le menu du lecteur propose une qualité inférieure.¦L’immagine di questo canale è troppo pesante per questo dispositivo. Nel menu del player c’è una qualità inferiore.¦Het beeld van deze zender is te zwaar voor dit apparaat. In het menu van de speler staat een lagere kwaliteit.¦صورة هذه القناة ثقيلة جدًا على هذا الجهاز. توجد جودة أقل في قائمة المشغل.¦Obraz tego kanału jest zbyt wymagający dla tego urządzenia. W menu odtwarzacza jest niższa jakość.¦该频道的画面对此设备来说负担过重。播放器菜单中有更低的画质。¦A imagem deste canal é pesada demais para este dispositivo. No menu do reprodutor há uma qualidade inferior.¦התמונה של הערוץ הזה כבדה מדי למכשיר הזה. בתפריט הנגן יש איכות נמוכה יותר.¦Зображення цього каналу заважке для цього пристрою. У меню програвача є нижча якість.
Originalversion¦Original version¦Orijinal dil¦Originalna verzija¦Originalna verzija¦Originalna verzija¦Versión original¦Version originale¦Versione originale¦Originele versie¦النسخة الأصلية¦Wersja oryginalna¦原声¦Versão original¦גרסה מקורית¦Оригінальна версія
Audiodeskription¦Audio description¦Sesli betimleme¦Audiodeskripcija¦Audiodeskripcija¦Audio-deskripcija¦Audiodescripción¦Audiodescription¦Audiodescrizione¦Audiodescriptie¦وصف صوتي¦Audiodeskrypcja¦口述影像¦Audiodescrição¦תיאור קולי¦Аудіоопис
"""
