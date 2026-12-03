package com.radix.data.seed

import com.radix.domain.model.Channel.BOTH
import com.radix.domain.model.Channel.OFFICE
import com.radix.domain.model.Channel.ONLINE
import com.radix.domain.model.Fact

private const val SSS_URL = "https://www.sss.gov.ph"
private const val PH_URL = "https://www.philhealth.gov.ph"
private const val PAGIBIG_URL = "https://www.pagibigfund.gov.ph"

/** SSS, PhilHealth and Pag-IBIG membership services. */
internal fun CatalogSeeder.seedSssPhilHealthPagIbig() {
    service("sss-number", "SSS", "SS number registration",
        "Get your lifetime Social Security number online.",
        "Your SS number is needed for employment, contributions, loans and benefits.",
        ONLINE, SSS_URL) {
        needs("NOT_SSS", "SSS_FORM", "BIRTH", "EMAIL")
        step("Open the online application", "Go to the SSS website and choose the SS number application.", ONLINE)
        step("Fill out your details", "Enter your personal information exactly as shown on your birth certificate.", ONLINE)
        step("Save your SS number", "Print or save the SS number and transaction details shown at the end.", ONLINE)
        step("Complete your record if asked", "If SSS asks for it, submit your birth certificate (or accepted substitute) at a branch.", OFFICE)
        source("Social Security System", SSS_URL)
    }

    service("sss-mysss", "SSS", "My.SSS online account registration",
        "Create the online account used for SSS contributions, loans and claims.",
        "Most SSS transactions now start from your My.SSS account.",
        ONLINE, SSS_URL) {
        needs("SSS_NUM", "EMAIL", "MOBILE")
        step("Start the registration", "On the SSS website, choose to register for a My.SSS account.", ONLINE)
        step("Verify your identity", "Enter your SS number and the contact details on your SSS record.", ONLINE)
        step("Activate your account", "Open the activation link sent to your email and set your password.", ONLINE)
        source("Social Security System", SSS_URL)
    }

    service("sss-umid", "SSS", "UMID card application",
        "Apply for the Unified Multi-Purpose ID card through SSS.",
        "The UMID card serves as a valid government ID and as your SSS card.",
        OFFICE, SSS_URL) {
        needs("SSS_NUM", "POSTED", "UMID_FORM", "ID")
        step("Check your record", "Make sure at least one contribution is posted under your SS number.", ONLINE)
        step("Fill out the application form", "Complete the UMID card application form.", OFFICE)
        step("Visit an SSS branch", "Submit the form and your ID, then have your photo, signature and fingerprints taken.", OFFICE)
        step("Wait for your card", "SSS will tell you how and when to receive the card.", OFFICE)
        source("Social Security System", SSS_URL)
    }

    service("sss-funeral", "SSS", "Funeral benefit claim",
        "Claim the SSS funeral benefit after paying for a member's funeral.",
        "A cash benefit for whoever paid the funeral expenses of a deceased SSS member or pensioner.",
        BOTH, SSS_URL) {
        needs("PAYER", "FUNERAL_FORM", "DEATH", "FUNERAL_OR", "ID")
        step("Gather the documents", "Get the PSA death certificate and the official receipt from the funeral parlor.", OFFICE)
        step("File the claim", "Submit the claim online through My.SSS or at an SSS branch.", BOTH)
        step("Wait for the decision", "SSS reviews the claim and releases the benefit to your registered account.", BOTH)
        source("Social Security System", SSS_URL)
    }

    service("ph-register", "PhilHealth", "PhilHealth member registration",
        "Register with PhilHealth and get your PhilHealth Identification Number (PIN).",
        "Your PIN is used for hospital benefits and for your employer's premium payments.",
        BOTH, PH_URL) {
        needs("NOT_PH", "PMRF", "ID")
        step("Fill out the PMRF", "Download the Member Registration Form or get one at a PhilHealth office.", BOTH)
        step("Submit your form and ID", "Hand them in at a PhilHealth office, or follow the online registration where available.", BOTH)
        step("Get your PIN", "Keep the PIN and Member Data Record you receive.", BOTH)
        source("PhilHealth", PH_URL)
    }

    service("ph-update", "PhilHealth", "PhilHealth member information update",
        "Update your name, civil status or other details on your PhilHealth record.",
        "Keep your record current so your benefits and dependents are processed correctly.",
        OFFICE, PH_URL) {
        needs("PIN", "PMRF", "ID")
        onlyIf("MARRIAGE", "If you are updating your civil status or name after marriage", Fact.CIVIL_STATUS, "MARRIED")
        onlyIf("BIRTH", "If you are correcting your name or date of birth", Fact.CORRECTING_RECORD, "YES")
        step("Fill out the PMRF", "Tick the update option and write only the details that change.", OFFICE)
        step("Attach supporting documents", "Bring the documents that prove the change, like a marriage certificate.", OFFICE)
        step("Submit at a PhilHealth office", "Hand in the form and documents and wait for your updated record.", OFFICE)
        source("PhilHealth", PH_URL)
    }

    service("pagibig-register", "Pag-IBIG", "Pag-IBIG membership registration",
        "Register online with Pag-IBIG Fund and get your MID number.",
        "Pag-IBIG membership is needed for savings, housing loans and multi-purpose loans.",
        ONLINE, PAGIBIG_URL) {
        needs("EARNING", "PAGIBIG_REG", "ID", "MOBILE")
        step("Open Virtual Pag-IBIG", "Choose membership registration on the Pag-IBIG Fund website.", ONLINE)
        step("Fill out your details", "Enter your personal and employment information.", ONLINE)
        step("Save your MID number", "Keep the registration tracking number and MID number you receive.", ONLINE)
        source("Pag-IBIG Fund", PAGIBIG_URL)
    }

    service("pagibig-update", "Pag-IBIG", "Pag-IBIG member information update",
        "Change your name, civil status or other details on your Pag-IBIG record.",
        "Correct records avoid delays when you apply for loans or claim your savings.",
        OFFICE, PAGIBIG_URL) {
        needs("MID", "MCIF", "ID")
        onlyIf("MARRIAGE", "If your name or civil status changed because of marriage", Fact.CIVIL_STATUS, "MARRIED")
        onlyIf("BIRTH", "If you are correcting your name or date of birth", Fact.CORRECTING_RECORD, "YES")
        step("Fill out the MCIF", "Write only the details that change and sign the form.", OFFICE)
        step("Submit at a Pag-IBIG branch", "Bring the form, your ID and the supporting documents.", OFFICE)
        step("Check your updated record", "Ask the branch how you'll be told once the update is done.", OFFICE)
        source("Pag-IBIG Fund", PAGIBIG_URL)
    }
}
