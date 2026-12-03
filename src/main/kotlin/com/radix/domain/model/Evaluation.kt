package com.radix.domain.model

/** The quality characteristics of ISO/IEC 25010 that the questionnaire asks about. */
enum class Characteristic(val label: String) {
    FUNCTIONAL_SUITABILITY("Functional suitability"),
    PERFORMANCE("Performance efficiency"),
    USABILITY("Usability"),
    RELIABILITY("Reliability"),
    SECURITY("Security"),
    MAINTAINABILITY("Maintainability"),
}

/** One statement rated from 1 (strongly disagree) to 5 (strongly agree). */
data class EvaluationItem(val key: String, val characteristic: Characteristic, val statement: String, val staffOnly: Boolean = false)

/**
 * The evaluation instrument. Keys are stored with each answer, so wording can be improved later
 * without losing results; never reuse a key for a different statement.
 */
object Questionnaire {
    val items: List<EvaluationItem> = listOf(
        EvaluationItem("FS1", Characteristic.FUNCTIONAL_SUITABILITY, "The checklist lists the requirements the service actually asks for."),
        EvaluationItem("FS2", Characteristic.FUNCTIONAL_SUITABILITY, "The order of the stages made sense: I could see what to get first."),
        EvaluationItem("FS3", Characteristic.FUNCTIONAL_SUITABILITY, "Alternatives and \"doesn't apply to me\" items were handled correctly for my situation."),
        EvaluationItem("PE1", Characteristic.PERFORMANCE, "Screens and the requirement tree respond without noticeable delay."),
        EvaluationItem("PE2", Characteristic.PERFORMANCE, "Updating a requirement re-checks my plan immediately."),
        EvaluationItem("US1", Characteristic.USABILITY, "I could start a folder and use the checklist without help."),
        EvaluationItem("US2", Characteristic.USABILITY, "The words, colours and icons make each status clear."),
        EvaluationItem("US3", Characteristic.USABILITY, "I would recommend Radix to someone preparing government documents."),
        EvaluationItem("RE1", Characteristic.RELIABILITY, "My folders and progress were still there after closing and reopening the app."),
        EvaluationItem("RE2", Characteristic.RELIABILITY, "The app didn't crash or lose my work while I used it."),
        EvaluationItem("SE1", Characteristic.SECURITY, "I trust that my account and personal information are protected."),
        EvaluationItem("SE2", Characteristic.SECURITY, "Only authorized staff can change the requirements."),
        EvaluationItem("MA1", Characteristic.MAINTAINABILITY, "Administrators can update a service's requirements quickly when an agency changes them.", staffOnly = true),
        EvaluationItem("MA2", Characteristic.MAINTAINABILITY, "The update history shows clearly who changed what and when.", staffOnly = true),
    )

    fun itemsFor(user: User) = items.filter { !it.staffOnly || user.isStaff }

    val scale = listOf(1 to "Strongly disagree", 2 to "Disagree", 3 to "Neutral", 4 to "Agree", 5 to "Strongly agree")

    /** The usual five-point interpretation of a weighted mean. */
    fun interpret(mean: Double): String = when {
        mean >= 4.21 -> "Strongly agree"
        mean >= 3.41 -> "Agree"
        mean >= 2.61 -> "Neutral"
        mean >= 1.81 -> "Disagree"
        else -> "Strongly disagree"
    }
}

/** Results for one characteristic or one statement. */
data class Score(val label: String, val mean: Double, val responses: Int) {
    val interpretation get() = Questionnaire.interpret(mean)
}

data class EvaluationResults(
    val respondents: Int,
    val applicants: Int,
    val staff: Int,
    val overall: Score?,
    val byCharacteristic: List<Score>,
    val byItem: List<Pair<EvaluationItem, Score>>,
    val comments: List<Pair<Long, String>>,
)

/** A measurable acceptance criterion and what the system measures for it right now. */
data class Criterion(val name: String, val measured: String, val target: String, val met: Boolean?, val how: String)
