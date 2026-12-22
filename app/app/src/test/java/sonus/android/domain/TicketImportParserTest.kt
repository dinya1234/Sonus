package sonus.android.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketImportParserTest {

    @Test
    fun `valid json parsed and trimmed`() {
        val result = TicketImportParser.parse(
            """[{"number":" 1 ","qrCode":" QR-1 ","ignored":"x"}]""",
        )

        assertTrue(result is TicketImportParser.Result.Valid)
        val tickets = (result as TicketImportParser.Result.Valid).tickets
        assertEquals(1, tickets.size)
        assertEquals("1", tickets[0].number)
        assertEquals("QR-1", tickets[0].qrCode)
        assertEquals(0, result.skipped)
    }

    @Test
    fun `malformed json rejected`() {
        assertTrue(
            TicketImportParser.parse("{not-an-array}") is TicketImportParser.Result.InvalidJson,
        )
    }

    @Test
    fun `empty array rejected`() {
        assertTrue(TicketImportParser.parse("[]") is TicketImportParser.Result.Empty)
    }

    @Test
    fun `rows without number or qr rejected`() {
        val result = TicketImportParser.parse("""[{"number":"1","qrCode":"QR-1"},{"number":"","qrCode":"QR-2"}]""")

        assertTrue(result is TicketImportParser.Result.InvalidRows)
    }

    @Test
    fun `null elements counted as skipped`() {
        val result = TicketImportParser.parse(
            """[null,{"number":"1","qrCode":"QR-1"},null]""",
        )

        assertTrue(result is TicketImportParser.Result.Valid)
        val valid = result as TicketImportParser.Result.Valid
        assertEquals(1, valid.tickets.size)
        assertEquals(2, valid.skipped)
    }

    @Test
    fun `duplicates inside request counted as skipped including number qr collision`() {
        val result = TicketImportParser.parse(
            """[
                {"number":"1","qrCode":"QR-1"},
                {"number":"1","qrCode":"QR-2"},
                {"number":"2","qrCode":"QR-1"},
                {"number":"QR-3","qrCode":"QR-3"},
                {"number":"3","qrCode":"QR-3"},
                {"number":"4","qrCode":"QR-4"}
            ]""",
        )

        assertTrue(result is TicketImportParser.Result.Valid)
        val valid = result as TicketImportParser.Result.Valid
        assertEquals(listOf("1", "QR-3", "4"), valid.tickets.map { it.number })
        assertEquals(3, valid.skipped)
    }

    @Test
    fun `all rows skipped keeps skipped count`() {
        val result = TicketImportParser.parse(
            """[null,null]""",
        )

        assertTrue(result is TicketImportParser.Result.Valid)
        val valid = result as TicketImportParser.Result.Valid
        assertTrue(valid.tickets.isEmpty())
        assertEquals(2, valid.skipped)
    }

    @Test
    fun `more than 5000 tickets rejected`() {
        val raw = (1..5001).joinToString(prefix = "[", postfix = "]") {
            """{"number":"$it","qrCode":"QR-$it"}"""
        }

        assertTrue(TicketImportParser.parse(raw) is TicketImportParser.Result.TooMany)
    }
}
