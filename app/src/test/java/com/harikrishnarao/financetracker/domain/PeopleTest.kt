package com.harikrishnarao.financetracker.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleTest {
    private fun person(s: String?) = PersonName.looksLikePerson(s)

    @Test fun `names from bank SMS are people`() {
        assertTrue(person("Pratibha RAO AL"))
        assertTrue(person("RAMESH KUMAR"))
        assertTrue(person("S Venkatesh"))
        assertTrue(person("Allur Harikrish"))
        assertTrue(person("Mohammed Imran Shaikh"))
    }

    @Test fun `personal UPI IDs are people`() {
        assertTrue(person("ramesh123@oksbi"))
        assertTrue(person("priya.k@okicici"))
        assertTrue(person("martin@okaxis"))
        assertTrue(person("9876543210@ybl"))
        assertTrue(person("919876543210@paytm"))
    }

    @Test fun `shops, companies and gateways are not people`() {
        assertFalse(person("Canteen Services"))
        assertFalse(person("TEA STALL"))
        assertFalse(person("Good Luck Traders"))
        assertFalse(person("Sai Krupa Medical"))
        assertFalse(person("Zomato LTD"))
        assertFalse(person("Razorpay Payments"))
        assertFalse(person("Google Play"))
        assertFalse(person("SBI Card"))
        assertFalse(person("Shree Ganesh Enterprises"))
    }

    @Test fun `shop UPI IDs are not people`() {
        assertFalse(person("paytmqr2810050501011abcd@paytm"))
        assertFalse(person("q123456789@ybl"))
        assertFalse(person("bharatpe.9000000000@fbpe"))
        assertFalse(person("ganeshstores@okaxis"))
        assertFalse(person("medicalshop99@ybl"))
    }

    @Test fun `single words, codes and empty values are not guessed`() {
        assertFalse(person("SWIGGY"))
        assertFalse(person("BLINKIT"))
        assertFalse(person("ABC123 XYZ"))
        assertFalse(person(""))
        assertFalse(person(null))
        assertFalse(person("Payment"))
        assertFalse(person("A B"))
    }
}
