package org.arviko.connect.ui

import org.junit.Assert.assertFalse
import org.junit.Test

/** La ayuda no inventa: ni cifras de precios, ni plazos, ni códigos USSD a la vista. */
class AyudaTest {
    @Test fun sinCifrasNiCodigosSinConfirmar() {
        PREGUNTAS.forEach { (p, r) ->
            val t = p + " " + r
            assertFalse(t, Regex("""\d+\s*(CUP|GB|MB|min|días|horas)""").containsMatchIn(t))
            assertFalse(t, Regex("""[*#]\d""").containsMatchIn(t))
        }
    }
}
