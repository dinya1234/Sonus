package sonus.android.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketFileParserTest {

    @Test
    fun `csv rows become json with first two columns`() {
        val result = TicketFileParser.parse(
            "tickets.csv",
            "number,qrCode\n1,QR-1\n2;QR-2\n3\tQR-3",
        )

        assertTrue(result is TicketFileParser.Result.JsonText)
        val json = (result as TicketFileParser.Result.JsonText).rawJson
        val parsed = TicketImportParser.parse(json)
        assertTrue(parsed is TicketImportParser.Result.Valid)
        val tickets = (parsed as TicketImportParser.Result.Valid).tickets
        assertEquals(listOf("1", "2", "3"), tickets.map { it.number })
        assertEquals(listOf("QR-1", "QR-2", "QR-3"), tickets.map { it.qrCode })
    }

    @Test
    fun `single column uses value as number and qr`() {
        val result = TicketFileParser.parse("tickets.txt", "ABC-1\nABC-2")

        val parsed = TicketImportParser.parse(
            (result as TicketFileParser.Result.JsonText).rawJson,
        ) as TicketImportParser.Result.Valid
        assertEquals(listOf("ABC-1", "ABC-2"), parsed.tickets.map { it.number })
        assertEquals(listOf("ABC-1", "ABC-2"), parsed.tickets.map { it.qrCode })
    }

    @Test
    fun `json file is passed through`() {
        val raw = """[{"number":"1","qrCode":"QR-1"}]"""
        val result = TicketFileParser.parse("tickets.json", raw)

        assertEquals(
            raw,
            (result as TicketFileParser.Result.JsonText).rawJson,
        )
    }

    @Test
    fun `empty content rejected`() {
        assertTrue(TicketFileParser.parse("tickets.csv", "  \n ") is TicketFileParser.Result.Empty)
    }
}
