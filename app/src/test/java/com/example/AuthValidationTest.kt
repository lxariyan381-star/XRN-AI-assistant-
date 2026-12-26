package com.example

import com.example.data.validateEmailOnly
import com.example.data.validateEmailPasswordInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun validateEmailOnly_acceptsValidEmailsAndRejectsInvalid() {
        assertNull(validateEmailOnly("user@xrn.ai"))
        assertNull(validateEmailOnly("  dev.user+1@example.co.in  "))
        assertNotNull(validateEmailOnly(""))
        assertNotNull(validateEmailOnly("   "))
        assertNotNull(validateEmailOnly("not-an-email"))
        assertNotNull(validateEmailOnly("missing@domain"))
    }

    @Test
    fun validateSignIn_requiresValidEmailAndMinPassword() {
        val valid = validateEmailPasswordInput("user@xrn.ai", "secret123", isCreateAccount = false)
        assertTrue(valid.isValid)

        val badEmail = validateEmailPasswordInput("bad", "secret123", isCreateAccount = false)
        assertFalse(badEmail.isValid)
        assertNotNull(badEmail.emailError)
        assertNull(badEmail.passwordError)

        val shortPass = validateEmailPasswordInput("user@xrn.ai", "12345", isCreateAccount = false)
        assertFalse(shortPass.isValid)
        assertNull(shortPass.emailError)
        assertNotNull(shortPass.passwordError)
    }

    @Test
    fun validateCreateAccount_checksConfirmPasswordMatch() {
        val valid = validateEmailPasswordInput(
            email = "new@xrn.ai",
            password = "strongpassword",
            confirmPassword = "strongpassword",
            isCreateAccount = true
        )
        assertTrue(valid.isValid)

        val missingConfirm = validateEmailPasswordInput(
            email = "new@xrn.ai",
            password = "strongpassword",
            confirmPassword = "",
            isCreateAccount = true
        )
        assertFalse(missingConfirm.isValid)
        assertEquals("Please confirm your password.", missingConfirm.confirmPasswordError)

        val mismatch = validateEmailPasswordInput(
            email = "new@xrn.ai",
            password = "strongpassword",
            confirmPassword = "differentpassword",
            isCreateAccount = true
        )
        assertFalse(mismatch.isValid)
        assertEquals("Passwords do not match.", mismatch.confirmPasswordError)
    }
}
