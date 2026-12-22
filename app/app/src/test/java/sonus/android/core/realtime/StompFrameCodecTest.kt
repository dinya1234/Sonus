package sonus.android.core.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StompFrameCodecTest {

    @Test
    fun `connect frame carries jwt and stomp headers`() {
        val frame = StompFrameCodec.connect("jwt-token")

        assertTrue(frame.startsWith("CONNECT\n"))
        assertTrue(frame.contains("Authorization:Bearer jwt-token\n"))
        assertTrue(frame.contains("login:jwt-token\n"))
        assertTrue(frame.contains("accept-version:1.2\n"))
        assertTrue(frame.endsWith("\n\n\u0000"))
    }

    @Test
    fun `subscribe frame targets chat topic`() {
        val frame = StompFrameCodec.subscribe("sub-0", "/topic/chats/ch1")

        assertTrue(frame.startsWith("SUBSCRIBE\n"))
        assertTrue(frame.contains("id:sub-0\n"))
        assertTrue(frame.contains("destination:/topic/chats/ch1\n"))
    }

    @Test
    fun `parse frame reads command headers and body`() {
        val frame = StompFrameCodec.parse(
            "MESSAGE\ndestination:/topic/chats/ch1\nmessage-id:7\n\n{\"type\":\"TYPING_STARTED\"}\u0000",
        )

        assertEquals("MESSAGE", frame?.command)
        assertEquals("/topic/chats/ch1", frame?.headers?.get("destination"))
        assertEquals("7", frame?.headers?.get("message-id"))
        assertEquals("{\"type\":\"TYPING_STARTED\"}", frame?.body)
    }

    @Test
    fun `parse ignores heartbeats and unknown commands`() {
        assertNull(StompFrameCodec.parse("\n"))
        assertNull(StompFrameCodec.parse("\u0000"))
        assertNull(StompFrameCodec.parse("UNKNOWN_COMMAND\n\nbody\u0000"))
        assertNull(StompFrameCodec.parse("PING\n\n\u0000"))
    }
}
