package com.ipvio.stream

// T-727: a movie or an episode whose file is damaged or incomplete.
// Format: de ¦ en ¦ tr ¦ bs ¦ hr ¦ sr ¦ es ¦ fr ¦ it ¦ nl ¦ ar ¦ pl ¦ zh ¦ pt ¦ he ¦ uk.
// Written by the assistant; not yet checked by native speakers.

/** Registers the rows of DictT727. Called once at app start (see Lang.kt). */
fun loadT727Texts() {
    I18nCore.load(DictT727)
}

internal const val FILE_SKIPPED = "Beschädigte Stelle übersprungen"
internal const val FILE_INCOMPLETE = "Die Datei des Anbieters ist unvollständig: Hier geht es nicht weiter."

val DictT727 = """
Beschädigte Stelle übersprungen¦Damaged part skipped¦Hasarlı bölüm atlandı¦Oštećeni dio je preskočen¦Oštećeni dio je preskočen¦Oštećeni deo je preskočen¦Parte dañada omitida¦Passage abîmé ignoré¦Parte danneggiata saltata¦Beschadigd deel overgeslagen¦تم تخطي الجزء التالف¦Pominięto uszkodzony fragment¦已跳过损坏的部分¦Parte danificada ignorada¦קטע פגום דולג¦Пошкоджений фрагмент пропущено
Die Datei des Anbieters ist unvollständig: Hier geht es nicht weiter.¦The provider's file is incomplete: it cannot go on from here.¦Sağlayıcının dosyası eksik: buradan devam edilemiyor.¦Datoteka provajdera je nepotpuna: odavde se ne može nastaviti.¦Datoteka pružatelja je nepotpuna: odavde se ne može nastaviti.¦Datoteka provajdera je nepotpuna: odavde ne može dalje.¦El archivo del proveedor está incompleto: no se puede continuar desde aquí.¦Le fichier du fournisseur est incomplet : la lecture ne peut pas continuer ici.¦Il file del fornitore è incompleto: da qui non si può proseguire.¦Het bestand van de aanbieder is onvolledig: vanaf hier gaat het niet verder.¦ملف المزود غير مكتمل: لا يمكن المتابعة من هنا.¦Plik dostawcy jest niekompletny: dalej nie można odtwarzać.¦提供商的文件不完整：无法从此处继续播放。¦O ficheiro do fornecedor está incompleto: não é possível continuar a partir daqui.¦הקובץ של הספק אינו שלם: אי אפשר להמשיך מכאן.¦Файл провайдера неповний: далі відтворити неможливо.
"""
