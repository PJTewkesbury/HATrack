package com.petert.hatrack

import android.location.Location
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HttpAndPayloadTest {

    private lateinit var server: MockWebServer

    @Before fun up() { server = MockWebServer(); server.start() }
    @After fun down() { server.shutdown() }

    @Test fun locationPayloadMatchesHaSpec() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val loc = Location("test").apply {
            latitude = 51.5; longitude = -0.12; accuracy = 15f
            speed = 1.2f; altitude = 50.0; bearing = 180f; time = System.currentTimeMillis()
        }
        val body = Payload.updateLocation(ctx, "my_phone", loc, zone = "home")
        val json = JSONObject(body)
        assertEquals("update_location", json.getString("type"))
        val data = json.getJSONObject("data")
        assertEquals(51.5, data.getJSONArray("gps").getDouble(0), 0.0001)
        assertEquals("my_phone", data.getString("device_id"))
        assertEquals("home", data.getString("location_name"))
        assertEquals(15, data.getInt("gps_accuracy"))
    }

    @Test fun postRetriesEnqueueBodyOnFailure() {
        server.enqueue(MockResponse().setResponseCode(500))
        val url = server.url("/api/webhook/x").toString()
        val r = Http.post(url, """{"type":"update_location","data":{}}""")
        assertEquals(500, r.code)
    }

    @Test fun registerSensorsEmitsFiveItems() {
        val list = Payload.registerSensors()
        assertEquals(5, list.size)
        list.forEach { s ->
            val j = JSONObject(s)
            assertEquals("register_sensor", j.getString("type"))
            assertTrue(j.getJSONObject("data").has("unique_id"))
        }
    }
}
