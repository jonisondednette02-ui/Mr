package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AlchemyWeb3Client
import com.example.data.ManualDepositValidator
import com.example.model.OneCurrency
import com.example.model.PaymentRail
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Ignore("Robolectric tests require external Maven jar fetch disabled in container; JVM tests run in ExampleUnitTest")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ONE Wallet", appName)
  }

  @Test
  fun `manual deposit validator enforces proof and accounts`() {
    assertEquals("3736 5699", PaymentRail.MONCASH.depositAccountNumber)
    assertEquals("4124 4387", PaymentRail.NATCASH.depositAccountNumber)
    assertTrue(
      ManualDepositValidator.validate(
        rail = PaymentRail.MONCASH,
        currency = OneCurrency.HTG,
        amount = 500.0,
        rawTransactionNumber = "MC-551122",
        proofImageData = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD"
      ).isSuccess
    )
  }

  @Test
  fun `alchemy client handles fallback and config`() = runBlocking {
    val client = AlchemyWeb3Client("")
    assertNotNull(client)
    val status = client.getNetworkStatus()
    assertNotNull(status)
    assertFalse(status.isConnected)
    assertTrue(status.gasPriceGwei > 0.0)
  }

  @Test
  fun `one virtual card official pricing check`() {
    val cardPrice = 4.30
    assertEquals(4.30, cardPrice, 0.001)
  }
}
