package com.radix.data.seed

import com.radix.domain.model.Channel.BOTH
import com.radix.domain.model.Fact
import com.radix.domain.model.Channel.OFFICE
import com.radix.domain.model.Channel.ONLINE

private const val PSA_URL = "https://psa.gov.ph"
private const val PSA_ONLINE = "https://www.psaserbilis.com.ph"
private const val NBI_URL = "https://clearance.nbi.gov.ph"

/** PSA civil registry requests and NBI clearances. */
internal fun CatalogSeeder.seedPsaAndNbi() {
    fun psaRequest(key: String, what: String, summary: String, extra: String) =
        service(key, "PSA", "$what copy request", summary, extra, BOTH, PSA_URL) {
            needs("ENTITLED", "PSA_FORM", "ID")
            onlyIf("AUTH", "If you are requesting for someone else", Fact.FOR_SOMEONE_ELSE, "YES")
            step("Choose how to request", "Order online through PSA's official online service for delivery, or visit a PSA Civil Registry System (CRS) outlet.", BOTH)
            step("Fill out the request", "Enter the names, date and place exactly as they appear in the civil registry. Mistakes can lead to a \"no record\" result.", BOTH)
            step("Pay the fee", "Pay at the outlet or through the payment channels shown online. Check the current fee on the PSA website before you go.", BOTH)
            step("Receive the certificate", "Claim it at the outlet with your receipt and ID, or wait for the courier. Check every detail before you leave.", BOTH)
            source("Philippine Statistics Authority", PSA_URL)
            source("PSA Serbilis online requests", PSA_ONLINE)
        }

    psaRequest("psa-birth", "Birth certificate",
        "Get a copy of a birth certificate on PSA security paper.",
        "Most government offices ask for a PSA-issued birth certificate as proof of identity, age and citizenship.")
    psaRequest("psa-marriage", "Marriage certificate",
        "Get a copy of a marriage certificate on PSA security paper.",
        "Used to update your civil status and name with SSS, PhilHealth, Pag-IBIG and other offices.")
    psaRequest("psa-death", "Death certificate",
        "Get a copy of a death certificate on PSA security paper.",
        "Needed for benefit claims, estate settlement and closing a deceased person's records.")
    psaRequest("psa-cenomar", "CENOMAR",
        "Get a Certificate of No Marriage Record (CENOMAR).",
        "Shows whether a person has a marriage on record. Often asked for before a wedding or for some visa applications.")

    service("nbi-new", "NBI", "NBI clearance (first time)",
        "Apply for your first NBI clearance online, then visit a branch for your photo and fingerprints.",
        "An NBI clearance shows whether you have a criminal record in the NBI database. Employers and embassies commonly ask for it.",
        BOTH, NBI_URL) {
        needs("NBI_ACCOUNT", "NBI_APPT", "ID", "ID2")
        step("Create your online account", "Sign up on the NBI Clearance website and confirm your email.", ONLINE)
        step("Fill out the application", "Complete your personal details exactly as they appear on your IDs.", ONLINE)
        step("Book an appointment and pay", "Choose a branch, date and time, then pay the fee through the listed payment channels. Keep your reference number.", ONLINE)
        step("Visit the branch", "Bring your reference number and valid IDs for your photo, signature and fingerprints.", OFFICE)
        step("Claim your clearance", "Most clearances are released the same day. If yours has a \"hit\", come back on the date the branch gives you.", OFFICE)
        source("NBI Clearance online services", NBI_URL)
    }

    service("nbi-renew", "NBI", "NBI clearance renewal (online)",
        "Renew an older NBI clearance online without a branch visit, when you're eligible.",
        "Online renewal reuses the photo and fingerprints from your previous clearance.",
        ONLINE, NBI_URL) {
        needs("OLD_NBI", "NBI_ACCOUNT", "ID")
        step("Log in to your account", "Use the NBI Clearance website and choose the renewal option.", ONLINE)
        step("Enter your old clearance details", "Type the clearance number from your previous NBI clearance.", ONLINE)
        step("Pay the renewal fee", "Pay through the listed payment channels and keep your reference number.", ONLINE)
        step("Get your renewed clearance", "Follow the website's instructions for download or delivery.", ONLINE)
        source("NBI Clearance online services", NBI_URL)
    }
}
