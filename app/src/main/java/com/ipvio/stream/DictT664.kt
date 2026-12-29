package com.ipvio.stream

// T-664: a movie or an episode without sound (PlayerScreen).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT664. Called once at app start (see Lang.kt). */
fun loadT664Texts() {
    I18nCore.load(DictT664)
}

/** With the name of the sound format behind it. */
internal const val NO_SOUND_CODEC = "Dieses Gerät kann den Ton dieses Titels nicht wiedergeben"
internal const val NO_SOUND = "In diesem Titel wurde kein lesbarer Ton gefunden"
internal const val WITHOUT_SOUND = "Ohne Ton abspielen"

val DictT664 = """
Dieses Gerät kann den Ton dieses Titels nicht wiedergeben ({0})¦This device cannot play the sound of this title ({0})¦Bu cihaz bu içeriğin sesini çalamıyor ({0})¦Ovaj uređaj ne može reproducirati zvuk ovog naslova ({0})¦Ovaj uređaj ne može reproducirati zvuk ovog naslova ({0})¦Ovaj uređaj ne može da reprodukuje zvuk ovog naslova ({0})¦Este dispositivo no puede reproducir el sonido de este título ({0})¦Cet appareil ne peut pas lire le son de ce titre ({0})¦Questo dispositivo non può riprodurre l’audio di questo titolo ({0})¦Dit apparaat kan het geluid van deze titel niet afspelen ({0})¦لا يستطيع هذا الجهاز تشغيل صوت هذا العنوان ({0})¦To urządzenie nie może odtworzyć dźwięku tego tytułu ({0})¦此设备无法播放该影片的声音（{0}）¦Este dispositivo não consegue reproduzir o som deste título ({0})¦המכשיר הזה לא יכול להשמיע את הצליל של הכותר הזה ({0})¦Цей пристрій не може відтворити звук цього відео ({0})
In diesem Titel wurde kein lesbarer Ton gefunden¦No readable sound was found in this title¦Bu içerikte okunabilir ses bulunamadı¦U ovom naslovu nije pronađen čitljiv zvuk¦U ovom naslovu nije pronađen čitljiv zvuk¦U ovom naslovu nije pronađen čitljiv zvuk¦No se encontró sonido legible en este título¦Aucun son lisible n’a été trouvé dans ce titre¦In questo titolo non è stato trovato alcun audio leggibile¦Er is geen leesbaar geluid gevonden in deze titel¦لم يتم العثور على صوت قابل للقراءة في هذا العنوان¦W tym tytule nie znaleziono czytelnego dźwięku¦在该影片中未找到可读取的声音¦Não foi encontrado som legível neste título¦לא נמצא צליל קריא בכותר הזה¦У цьому відео не знайдено звуку, який можна прочитати
Ohne Ton abspielen¦Play without sound¦Sessiz oynat¦Pusti bez zvuka¦Reproduciraj bez zvuka¦Pusti bez zvuka¦Reproducir sin sonido¦Lire sans le son¦Riproduci senza audio¦Zonder geluid afspelen¦تشغيل بدون صوت¦Odtwarzaj bez dźwięku¦无声播放¦Reproduzir sem som¦ניגון ללא צליל¦Відтворити без звуку
"""
