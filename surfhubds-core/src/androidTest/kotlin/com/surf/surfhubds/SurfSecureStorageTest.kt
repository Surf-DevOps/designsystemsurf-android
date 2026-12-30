package com.surf.surfhubds

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.surf.surfhubds.security.SurfSecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class SurfSecureStorageTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("secure_storage_test", Context.MODE_PRIVATE)

    @Before
    fun setUp() {
        prefs.edit().clear().commit()
    }

    @Test
    fun encryptsAndSurvivesNewProcess() {
        SurfSecureStorage.create(context).putString(prefs, "msisdn", "11999998888")
        assertFalse(prefs.getString("msisdn", "")!!.contains("11999998888"))
        assertEquals("11999998888", SurfSecureStorage.create(context).getString(prefs, "msisdn"))
    }

    @Test
    fun oldPlaintextIsReadAndEncrypted() {
        prefs.edit().putString("msisdn", "11999998888").commit()
        val storage = SurfSecureStorage.create(context)
        assertEquals("11999998888", storage.getString(prefs, "msisdn"))
        assertFalse(prefs.getString("msisdn", "")!!.contains("11999998888"))
        assertEquals("11999998888", storage.getString(prefs, "msisdn"))
    }

    @Test
    fun withoutKeyOldValueStaysAndNewValueNeverReachesDisk() {
        prefs.edit().putString("msisdn", "11999998888").commit()
        val storage = SurfSecureStorage { null }
        assertEquals("11999998888", storage.getString(prefs, "msisdn"))
        assertEquals("11999998888", prefs.getString("msisdn", null))
        storage.putString(prefs, "pix", "pix-code")
        assertEquals("pix-code", storage.getString(prefs, "pix"))
        assertNull(prefs.getString("pix", null))
    }

    @Test
    fun movedValueReadsAsAbsent() {
        val storage = SurfSecureStorage.create(context)
        val sealed = storage.encrypt("a", "secret")!!
        assertEquals("secret", storage.decrypt("a", sealed))
        assertNull(storage.decrypt("b", sealed))
    }

    @Test
    fun lostKeystoreKeyIsRecreatedWithoutCrashing() {
        SurfSecureStorage.create(context).putString(prefs, "msisdn", "11999998888")
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            .deleteEntry(SurfSecureStorage.KEY_ALIAS)
        val storage = SurfSecureStorage.create(context)
        assertNull(storage.getString(prefs, "msisdn"))
        assertNotNull(storage.encrypt("msisdn", "11999998888"))
    }
}
