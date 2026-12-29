package com.ipvio.stream

// T-655: sound decoded in the app after an error or on request (PlayerScreen, TracksPanel).
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT655. Called once at app start (see Lang.kt). */
fun loadT655Texts() {
    I18nCore.load(DictT655)
}

internal const val SOUND_RESCUED = "Tonfehler – die App dekodiert den Ton jetzt selbst"
internal const val SOUND_IN_APP = "Der Ton wird ab jetzt immer in der App dekodiert. Ändern kannst du das in den Einstellungen unter „Tonausgabe“."
internal const val NO_SOUND_HERE = "Kein Ton? In der App dekodieren"

val DictT655 = """
Tonfehler – die App dekodiert den Ton jetzt selbst¦Sound error – the app now decodes the sound itself¦Ses hatası – sesi artık uygulama çözüyor¦Greška zvuka – aplikacija sada sama dekodira zvuk¦Pogreška zvuka – aplikacija sada sama dekodira zvuk¦Greška zvuka – aplikacija sada sama dekodira zvuk¦Error de sonido: la app decodifica ahora el sonido¦Erreur de son – l’app décode maintenant le son elle-même¦Errore audio – ora l’app decodifica da sola l’audio¦Geluidsfout – de app decodeert het geluid nu zelf¦خطأ في الصوت – التطبيق يفك ترميز الصوت بنفسه الآن¦Błąd dźwięku – aplikacja sama dekoduje teraz dźwięk¦声音出错 – 现在由应用自行解码声音¦Erro de som – o app agora decodifica o som¦שגיאת שמע – האפליקציה מפענחת כעת את השמע בעצמה¦Помилка звуку – тепер застосунок сам декодує звук
Der Ton wird ab jetzt immer in der App dekodiert. Ändern kannst du das in den Einstellungen unter „Tonausgabe“.¦From now on the sound is always decoded in the app. You can change this in the settings under “Sound output”.¦Ses artık her zaman uygulamada çözülür. Bunu ayarlarda “Ses çıkışı” altında değiştirebilirsin.¦Zvuk se od sada uvijek dekodira u aplikaciji. To možeš promijeniti u postavkama pod „Izlaz zvuka“.¦Zvuk se od sada uvijek dekodira u aplikaciji. To možeš promijeniti u postavkama pod „Izlaz zvuka“.¦Zvuk se od sada uvek dekodira u aplikaciji. To možeš da promeniš u podešavanjima pod „Izlaz zvuka“.¦A partir de ahora el sonido siempre se decodifica en la app. Puedes cambiarlo en los ajustes, en «Salida de sonido».¦Le son est désormais toujours décodé dans l’app. Tu peux changer cela dans les réglages, sous « Sortie son ».¦Da ora l’audio viene sempre decodificato nell’app. Puoi cambiarlo nelle impostazioni, alla voce “Uscita audio”.¦Het geluid wordt vanaf nu altijd in de app gedecodeerd. Je kunt dit wijzigen in de instellingen bij “Geluidsuitvoer”.¦من الآن فصاعدًا يُفك ترميز الصوت دائمًا داخل التطبيق. يمكنك تغيير ذلك في الإعدادات ضمن «مخرج الصوت».¦Od teraz dźwięk jest zawsze dekodowany w aplikacji. Możesz to zmienić w ustawieniach w pozycji „Wyjście dźwięku”.¦从现在起，声音始终在应用内解码。可在设置的“声音输出”中更改。¦A partir de agora o som é sempre decodificado no app. Podes mudar isto nas definições, em “Saída de som”.¦מעכשיו השמע תמיד מפוענח באפליקציה. אפשר לשנות זאת בהגדרות תחת „פלט שמע“.¦Відтепер звук завжди декодується в застосунку. Це можна змінити в налаштуваннях у пункті «Вихід звуку».
Kein Ton? In der App dekodieren¦No sound? Decode in the app¦Ses yok mu? Uygulamada çöz¦Nema zvuka? Dekodiraj u aplikaciji¦Nema zvuka? Dekodiraj u aplikaciji¦Nema zvuka? Dekodiraj u aplikaciji¦¿Sin sonido? Decodificar en la app¦Pas de son ? Décoder dans l’app¦Nessun audio? Decodifica nell’app¦Geen geluid? In de app decoderen¦لا يوجد صوت؟ فك الترميز في التطبيق¦Brak dźwięku? Dekoduj w aplikacji¦没有声音？在应用内解码¦Sem som? Decodificar no app¦אין שמע? לפענח באפליקציה¦Немає звуку? Декодувати в застосунку
"""
