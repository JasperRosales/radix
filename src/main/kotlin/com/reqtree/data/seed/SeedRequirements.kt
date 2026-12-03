package com.reqtree.data.seed

import com.reqtree.domain.model.Category.FORM
import com.reqtree.domain.model.Category.PRIMARY
import com.reqtree.domain.model.Category.QUALIFICATION
import com.reqtree.domain.model.Category.SUPPORTING

/*
 * Starter agencies and reusable requirements. This is general public guidance gathered for the
 * prototype; every service starts as "Not yet verified" until an administrator checks it
 * against the agency's official source.
 */
internal fun CatalogSeeder.seedRequirements() {
    agency("PSA", "Philippine Statistics Authority", "Keeps the civil registry and issues birth, marriage and death certificates. Also runs the PhilSys national ID.", "https://psa.gov.ph", 0xFF3E64A8)
    agency("NBI", "National Bureau of Investigation", "Issues NBI clearances used for jobs, travel and other transactions.", "https://clearance.nbi.gov.ph", 0xFF8B3A62)
    agency("SSS", "Social Security System", "Social insurance for private-sector employees, self-employed, OFW and voluntary members.", "https://www.sss.gov.ph", 0xFF1F7A8C)
    agency("PhilHealth", "Philippine Health Insurance Corporation", "National health insurance that covers every Filipino.", "https://www.philhealth.gov.ph", 0xFF5E7D2E)
    agency("Pag-IBIG", "Pag-IBIG Fund (HDMF)", "Home Development Mutual Fund: savings, housing and short-term loans for members.", "https://www.pagibigfund.gov.ph", 0xFFB4651E)

    // Identity and civil registry documents
    requirement("ID", "Valid government-issued ID", PRIMARY,
        "One current ID with your photo and signature, such as a PhilSys National ID, passport, driver's license, UMID or postal ID. Bring the original and a photocopy.",
        issuer = "Any government ID issuer", howToGet = "No ID yet? The PhilSys National ID is free.", validity = "Must not be expired.")
    requirement("ID2", "Second valid government-issued ID", SUPPORTING,
        "A different ID from your first one, also with your photo and signature.", validity = "Must not be expired.")
    requirement("PHILID", "PhilSys National ID (PhilID or ePhilID)", PRIMARY,
        "The national ID from the Philippine Identification System. The printed ePhilID is accepted as a valid ID.",
        issuer = "Philippine Statistics Authority", howToGet = "Register at a PhilSys registration center; it's free.")
    requirement("BIRTH", "PSA birth certificate", PRIMARY,
        "Your birth certificate printed on PSA security paper.", issuer = "Philippine Statistics Authority",
        howToGet = "Request a copy online or at a PSA outlet.", validity = "Some offices ask for a recently issued copy.", from = "psa-birth")
    requirement("MARRIAGE", "PSA marriage certificate", PRIMARY,
        "Your marriage certificate printed on PSA security paper.", issuer = "Philippine Statistics Authority", from = "psa-marriage")
    requirement("DEATH", "PSA death certificate", PRIMARY,
        "The death certificate of the deceased, printed on PSA security paper.", issuer = "Philippine Statistics Authority", from = "psa-death")
    requirement("BAPTISMAL", "Baptismal certificate", SUPPORTING,
        "Issued by the parish where you were baptised. Ask for a copy with the parish seal.", issuer = "Your parish")
    requirement("AUTH", "Authorization letter with the owner's ID", SUPPORTING,
        "A signed letter from the document owner naming you as their representative, plus a copy of the owner's valid ID.")
    requirement("ENTITLED", "Entitled to request the record", QUALIFICATION,
        "You are the owner of the record, their spouse, parent, child or guardian, or their authorized representative.")
    requirement("PSA_FORM", "PSA certificate request form", FORM,
        "The request form for the certificate. Fill it out online, or get one at the PSA outlet.", issuer = "Philippine Statistics Authority")

    // Contact details and online accounts
    requirement("EMAIL", "Active email address", SUPPORTING, "Used to sign up for online accounts and to receive confirmations.")
    requirement("MOBILE", "Active mobile number", SUPPORTING, "Used for one-time passwords and text updates.")
    requirement("NBI_ACCOUNT", "NBI Clearance online account", FORM,
        "Sign up on the NBI Clearance website and fill out your personal details.", issuer = "National Bureau of Investigation",
        howToGet = "Register at clearance.nbi.gov.ph.")
    requirement("NBI_APPT", "NBI appointment and reference number", SUPPORTING,
        "Pick a branch, date and time, then pay the clearance fee online. You'll get a reference number to bring to your appointment.",
        issuer = "National Bureau of Investigation")
    requirement("OLD_NBI", "Previous NBI clearance", SUPPORTING,
        "Your old NBI clearance. Its details are used for online renewal.", issuer = "National Bureau of Investigation",
        validity = "Check the NBI website for which older clearances can be renewed online.", from = "nbi-new")

    // SSS
    requirement("NOT_SSS", "No existing SS number", QUALIFICATION, "You have never been issued an SS number. Each person gets only one, for life.")
    requirement("SSS_FORM", "SS number online application", FORM, "The online SS number application on the SSS website.", issuer = "Social Security System")
    requirement("SSS_NUM", "SS number", SUPPORTING, "Your permanent Social Security number.", issuer = "Social Security System", from = "sss-number")
    requirement("POSTED", "At least one posted contribution", QUALIFICATION, "Your SSS record shows at least one contribution payment.")
    requirement("UMID_FORM", "UMID card application form", FORM, "The application form for the Unified Multi-Purpose ID card.", issuer = "Social Security System")
    requirement("PAYER", "Paid for the member's funeral", QUALIFICATION, "You are the person who paid for the funeral of the deceased SSS member.")
    requirement("FUNERAL_FORM", "Funeral claim application", FORM, "The SSS funeral benefit claim form.", issuer = "Social Security System")
    requirement("FUNERAL_OR", "Official receipt of funeral expenses", SUPPORTING,
        "The receipt from the funeral parlor, in the name of the person who paid.", issuer = "Funeral parlor")

    // PhilHealth
    requirement("NOT_PH", "Not yet registered with PhilHealth", QUALIFICATION, "You don't have a PhilHealth Identification Number (PIN) yet.")
    requirement("PMRF", "PhilHealth Member Registration Form (PMRF)", FORM,
        "Used for first-time registration and for updating member information.", issuer = "PhilHealth")
    requirement("PIN", "PhilHealth Identification Number (PIN)", SUPPORTING, "Your permanent PhilHealth number.", issuer = "PhilHealth", from = "ph-register")

    // Pag-IBIG
    requirement("EARNING", "Eligible for Pag-IBIG membership", QUALIFICATION,
        "You are employed, self-employed, an OFW, or otherwise eligible to join Pag-IBIG Fund.")
    requirement("PAGIBIG_REG", "Pag-IBIG online membership registration", FORM,
        "The membership registration on Virtual Pag-IBIG.", issuer = "Pag-IBIG Fund")
    requirement("MID", "Pag-IBIG MID number", SUPPORTING, "Your permanent Pag-IBIG membership ID number.", issuer = "Pag-IBIG Fund", from = "pagibig-register")
    requirement("MCIF", "Members' Change of Information Form (MCIF)", FORM, "The form for changing your Pag-IBIG member details.", issuer = "Pag-IBIG Fund")

    // Prerequisite relationships (shared by every service)
    prerequisite("PHILID", "BIRTH", "PhilSys registration asks for a PSA birth certificate or another accepted document.")
    prerequisite("SSS_NUM", "BIRTH", "SSS issues SS numbers based on your birth certificate or an accepted substitute.")
    prerequisite("POSTED", "SSS_NUM", "Contributions are posted under your SS number.")
    prerequisite("UMID_FORM", "SSS_NUM", "The form asks for your SS number.")
    prerequisite("PIN", "ID", "PhilHealth registration asks for a valid ID.")
    prerequisite("MID", "ID", "Pag-IBIG registration asks for a valid ID.")
    prerequisite("NBI_ACCOUNT", "EMAIL", "The NBI website confirms new accounts by email.")
    prerequisite("NBI_APPT", "NBI_ACCOUNT", "Appointments are booked from your online account.")
    prerequisite("PAGIBIG_REG", "EMAIL", "Virtual Pag-IBIG sends your registration details by email.")
    prerequisite("FUNERAL_FORM", "DEATH", "The claim form asks for the details on the death certificate.")

    // Officially accepted substitutes
    alternative("ID", "PHILID", "No ID yet? A PhilSys National ID counts as a valid government ID.")
    alternative("ID2", "PHILID", "A PhilSys National ID can serve as your second ID.")
    alternative("BIRTH", "BAPTISMAL", "Accepted by SSS when a PSA birth certificate isn't available.", agency = "SSS")
    alternative("ID", "BIRTH", "PhilHealth accepts a PSA birth certificate when you have no valid ID.", agency = "PhilHealth")
}
