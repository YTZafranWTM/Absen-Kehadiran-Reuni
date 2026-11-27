package com.example

import com.example.data.export.Formatters
import com.example.data.model.ThemeMode
import com.example.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `role permissions enforce RBAC correctly`() {
        assertTrue(UserRole.SUPER_ADMIN.canManageUsers())
        assertTrue(UserRole.SUPER_ADMIN.canManageSettings())
        assertFalse(UserRole.ADMIN_PANITIA.canManageUsers())
        assertTrue(UserRole.ADMIN_PANITIA.canVerifyPayments())
        assertTrue(UserRole.PETUGAS_REGISTRASI.canScanAttendance())
        assertFalse(UserRole.PETUGAS_REGISTRASI.canVerifyPayments())
        assertFalse(UserRole.PESERTA.canViewDashboard())
        assertEquals("Peserta Reuni", UserRole.PESERTA.label)
    }

    @Test
    fun `theme mode cycles through system light and dark`() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.SYSTEM.next())
        assertEquals(ThemeMode.DARK, ThemeMode.LIGHT.next())
        assertEquals(ThemeMode.SYSTEM, ThemeMode.DARK.next())
    }

    @Test
    fun `utc date formatter produces expected Indonesian date`() {
        // 2026-12-20T00:00:00Z = 1797724800000L
        val formatted = Formatters.fullDateUtc(1797724800000L)
        assertTrue(formatted.contains("2026"))
        assertTrue(formatted.contains("20"))
    }
}
