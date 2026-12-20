package com.zupp.gestures

import com.zupp.gestures.service.BankingApps
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BankingAppsTest {
    @Test
    fun knownPaymentAndBankingPackagesAreProtected() {
        assertTrue(BankingApps.isProtectedPackage("com.phonepe.app"))
        assertTrue(BankingApps.isProtectedPackage("com.google.android.apps.nbu.paisa.user"))
        assertTrue(BankingApps.isProtectedPackage("in.org.npci.upiapp"))
        assertTrue(BankingApps.isProtectedPackage("net.one97.paytm"))
        assertTrue(BankingApps.isProtectedPackage("com.dreamplug.androidapp"))
        assertTrue(BankingApps.isProtectedPackage("com.hdfcbank.android.now"))
        assertTrue(BankingApps.isProtectedPackage("com.kotak811mobilebankingapp.instantsavingsupiscanandpayrecharge"))
        assertTrue(BankingApps.isProtectedPackage("com.google.android.apps.walletnfcrel"))
    }

    @Test
    fun systemAndUnrelatedPackagesAreNotProtected() {
        assertFalse(BankingApps.isProtectedPackage("com.android.credentialmanager"))
        assertFalse(BankingApps.isProtectedPackage("com.google.android.apps.credentialmanager"))
        assertFalse(BankingApps.isProtectedPackage("com.google.android.compos.payload"))
        assertFalse(BankingApps.isProtectedPackage("com.android.systemui.plugin.globalactions.wallet"))
        assertFalse(BankingApps.isProtectedPackage("com.zupp.gestures"))
        assertFalse(BankingApps.isProtectedPackage("com.android.chrome"))
        assertFalse(BankingApps.isProtectedPackage("com.google.android.youtube"))
    }
}
