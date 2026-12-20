package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppIntegrityGuard
import com.example.data.RemoteConfigParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4SecurityAndConfigTest {
  @Test
  fun obfuscatedEndpoints_decodeToExpectedHttpsUrls() {
    assertEquals(
      "https://raw.githubusercontent.com/bfactuals/Notes-app/main/config.json",
      AppIntegrityGuard.configEndpoint()
    )
    assertEquals(
      "https://github.com/bfactuals/Notes-app/releases/latest/download/update.json",
      AppIntegrityGuard.versionEndpoint()
    )
  }

  @Test
  fun appIntegrityGuard_verifiesPackageNameSafely() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val status = AppIntegrityGuard.verifyAppIntegrity(context)
    assertTrue(status.packageMatches)
  }

  @Test
  fun remoteConfigParser_parsesAndSanitizesPromoCard() {
    val json = """
      {
        "promoCard": {
          "enabled": true,
          "showInDrawer": true,
          "showOnHome": true,
          "id": "promo_v1",
          "title": "Check out Veil Desktop",
          "subtitle": "Sync-free local markdown companion",
          "buttonText": "Explore",
          "url": "https://github.com/bfactuals/Notes-app"
        }
      }
    """.trimIndent()

    val config = RemoteConfigParser.parseConfig(json)
    assertNotNull(config)
    val promo = config!!.promoCard
    assertTrue(promo.isValidDisplayable)
    assertTrue(promo.showInDrawer)
    assertTrue(promo.showOnHome)
    assertEquals("promo_v1", promo.resolvedId)
    assertEquals("Check out Veil Desktop", promo.title)
    assertEquals("Explore", promo.buttonText)
  }

  @Test
  fun remoteConfigParser_blocksInsecureHttpPromoUrl() {
    val json = """
      {
        "promoCard": {
          "enabled": true,
          "showInDrawer": true,
          "title": "Unsafe Promo",
          "url": "http://example.com/unsafe"
        }
      }
    """.trimIndent()

    val config = RemoteConfigParser.parseConfig(json)
    assertNotNull(config)
    assertFalse(config!!.promoCard.isValidDisplayable)
  }
}
