package com.davidsant7e.sacerdotisa.motor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Valores reales de `android.text.InputType` (TYPE_CLASS_* | TYPE_TEXT_VARIATION_* | banderas). */
class CamposSensiblesTest {

    @Test fun contrasenasDeTextoSonSensibles() {
        assertTrue(esCampoSensible(0x81))        // TEXT | PASSWORD
        assertTrue(esCampoSensible(0x91))        // TEXT | VISIBLE_PASSWORD
        assertTrue(esCampoSensible(0xe1))        // TEXT | WEB_PASSWORD
        assertTrue(esCampoSensible(0x81 or 0x8000)) // con bandera NO_SUGGESTIONS
    }

    @Test fun correosYDireccionesWebSonSensibles() {
        assertTrue(esCampoSensible(0x21))        // TEXT | EMAIL_ADDRESS
        assertTrue(esCampoSensible(0xd1))        // TEXT | WEB_EMAIL_ADDRESS
        assertTrue(esCampoSensible(0x11))        // TEXT | URI
    }

    @Test fun numerosYTelefonosSonSensibles() {
        assertTrue(esCampoSensible(0x2))         // NUMBER
        assertTrue(esCampoSensible(0x12))        // NUMBER | PASSWORD (PIN)
        assertTrue(esCampoSensible(0x2002))      // NUMBER | DECIMAL
        assertTrue(esCampoSensible(0x3))         // PHONE
    }

    @Test fun textoNormalNoEsSensible() {
        assertFalse(esCampoSensible(0x1))        // TEXT
        assertFalse(esCampoSensible(0x4001))     // TEXT | CAP_SENTENCES
        assertFalse(esCampoSensible(0x20001))    // TEXT | MULTI_LINE
        assertFalse(esCampoSensible(0x24001))    // TEXT | CAP_SENTENCES | MULTI_LINE
        assertFalse(esCampoSensible(0x31))       // TEXT | EMAIL_SUBJECT
        assertFalse(esCampoSensible(0x41))       // TEXT | SHORT_MESSAGE (chat)
        assertFalse(esCampoSensible(0x51))       // TEXT | LONG_MESSAGE
        assertFalse(esCampoSensible(0x61))       // TEXT | PERSON_NAME
        assertFalse(esCampoSensible(0x0))        // sin tipo
        assertFalse(esCampoSensible(0x4))        // DATETIME
    }

    /** Casos borde que propuso la revisión independiente del 6 dic. */
    @Test fun casosBorde() {
        assertFalse(esCampoSensible(0xa1))       // TEXT | WEB_EDIT_TEXT
        assertFalse(esCampoSensible(0xb1))       // TEXT | FILTER
        assertFalse(esCampoSensible(0xc1))       // TEXT | PHONETIC
        assertFalse(esCampoSensible(0x14))       // DATETIME | DATE (0x10 no es URI fuera de TEXT)
        assertFalse(esCampoSensible(0x24))       // DATETIME | TIME
        assertTrue(esCampoSensible(0x2012))      // NUMBER | DECIMAL | PASSWORD
        assertTrue(esCampoSensible(0x81 or 0x80000)) // PASSWORD con banderas altas
    }
}
