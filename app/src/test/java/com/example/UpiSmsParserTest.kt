package com.example

import com.example.data.DebtEntity
import com.example.data.ExpenseEntity
import com.example.data.UpiSmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class UpiSmsParserTest {
    private val now = Calendar.getInstance().timeInMillis

    @Test
    fun parsesDebitedUpiMessage() {
        val sms = "Rs.450.00 debited from A/c ****1234 to SWIGGY LTD via UPI on 12-Dec-26. UPI/512345678901/SWIGGY"
        val parsed = UpiSmsParser.parse(sms, now)
        assertNotNull(parsed)
        assertEquals(450.0, parsed!!.amount, 0.001)
        assertEquals("debit", parsed.direction)
        assertTrue(parsed.merchant.contains("SWIGGY"))
        assertEquals("512345678901", parsed.reference)
    }

    @Test
    fun parsesCreditedUpiMessage() {
        val sms = "You have received ₹1,200.00 from Priya Sharma via UPI. Ref#9876543210"
        val parsed = UpiSmsParser.parse(sms, now)
        assertNotNull(parsed)
        assertEquals(1200.0, parsed!!.amount, 0.001)
        assertEquals("credit", parsed.direction)
        assertTrue(parsed.merchant.contains("Priya Sharma"))
        assertEquals("9876543210", parsed.reference)
    }

    @Test
    fun ignoresNonPaymentMessages() {
        assertNull(UpiSmsParser.parse("Your OTP is 482910. Do not share it.", now))
        assertNull(UpiSmsParser.parse("Your monthly bill of Rs.199 is due tomorrow.", now))
    }

    @Test
    fun detectsReferenceDuplicate() {
        val sms = "Paid Rs.99 to NETFLIX via UPI. UPI/512345678901/NETFLIX"
        val parsed = UpiSmsParser.parse(sms, now)!!
        val existing = ExpenseEntity(
            id = "e1", amount = 99.0, date = parsed.date, categoryId = "subscriptions",
            note = "NETFLIX UPI/512345678901/NETFLIX"
        )
        assertTrue(UpiSmsParser.isDuplicate(parsed, listOf(existing), emptyList()))
        assertFalse(UpiSmsParser.isDuplicate(parsed, emptyList(), emptyList()))
    }

    @Test
    fun detectsSameDayAmountMerchantDuplicate() {
        val sms = "Rs.250 paid to CHAI POINT via UPI"
        val parsed = UpiSmsParser.parse(sms, now)!!
        val existing = DebtEntity(
            id = "d1", personId = "p1", dir = "i_owe", amount = 250.0,
            date = parsed.date, note = "CHAI POINT"
        )
        assertTrue(UpiSmsParser.isDuplicate(parsed, emptyList(), listOf(existing)))
    }
}
