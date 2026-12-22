package sonus.android.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorsTest {

    @Test
    fun `valid emails are accepted`() {
        assertTrue(Validators.isValidEmail("ivan@example.com"))
        assertTrue(Validators.isValidEmail("ivan.petrov+tag@example.co.uk"))
        assertTrue(Validators.isValidEmail(" ivan@example.com "))
    }

    @Test
    fun `invalid emails are rejected`() {
        assertFalse(Validators.isValidEmail(""))
        assertFalse(Validators.isValidEmail("ivan"))
        assertFalse(Validators.isValidEmail("ivan@"))
        assertFalse(Validators.isValidEmail("@example.com"))
        assertFalse(Validators.isValidEmail("ivan@example"))
        assertFalse(Validators.isValidEmail("ivan example@mail.com"))
    }

    @Test
    fun `password length is between 8 and 72`() {
        assertFalse(Validators.isPasswordLengthValid("1234567"))
        assertTrue(Validators.isPasswordLengthValid("12345678"))
        assertTrue(Validators.isPasswordLengthValid("a".repeat(72)))
        assertFalse(Validators.isPasswordLengthValid("a".repeat(73)))
    }

    @Test
    fun `names must be non blank and up to 100 characters`() {
        assertFalse(Validators.isNameValid(""))
        assertFalse(Validators.isNameValid("   "))
        assertTrue(Validators.isNameValid("Иван"))
        assertTrue(Validators.isNameValid("И".repeat(100)))
        assertFalse(Validators.isNameValid("И".repeat(101)))
    }
}
