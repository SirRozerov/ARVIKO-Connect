package org.arviko.connect.nauta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Nada sale del teléfono por copias ni por el paso a un teléfono nuevo (Android 12+). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CopiaDatosTest {
    @Test fun sinCopiaNiTraspaso() {
        val app = RuntimeEnvironment.getApplication()
        val info = app.packageManager.getApplicationInfo(app.packageName, 0)
        assertEquals(0, info.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP)
        val xml = app.resources.getXml(org.arviko.connect.R.xml.reglas_extraccion)
        val excluidos = mutableMapOf<String, MutableSet<String>>()
        var seccion = ""
        while (xml.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (xml.eventType != org.xmlpull.v1.XmlPullParser.START_TAG) continue
            when (xml.name) {
                "cloud-backup", "device-transfer" -> seccion = xml.name
                "exclude" -> excluidos.getOrPut(seccion) { mutableSetOf() }.add(xml.getAttributeValue(null, "domain"))
            }
        }
        listOf("cloud-backup", "device-transfer").forEach { s ->
            assertTrue(s, excluidos[s].orEmpty().containsAll(listOf("root", "file", "database", "sharedpref")))
        }
    }
}
