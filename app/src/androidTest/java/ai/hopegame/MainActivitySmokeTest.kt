package ai.hopegame

import android.test.ActivityInstrumentationTestCase2

class MainActivitySmokeTest : ActivityInstrumentationTestCase2<MainActivity>(MainActivity::class.java) {
    fun testStudioHomeRenders() {
        val activity = activity
        assertNotNull(activity.findViewById(android.R.id.content))
        assertEquals("Hopegame", activity.getString(R.string.app_name))
    }

    fun testProviderSecretIsEncryptedAtRest() {
        val context = instrumentation.targetContext
        val vault = ProviderVault(context)
        val secret = "hopegame-test-secret-not-plaintext"
        vault.save(secret)
        val stored = context.getSharedPreferences("provider_vault_v1", 0).getString("key", "")
        assertNotNull(stored)
        assertFalse(stored!!.contains(secret))
        assertEquals(secret, vault.load())
        vault.save("")
    }
}
