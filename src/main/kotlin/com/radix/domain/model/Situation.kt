package com.radix.domain.model

/** Whether an answer belongs to the person (asked once) or to one folder (asked per application). */
enum class FactScope { PROFILE, FOLDER }

data class FactOption(val key: String, val label: String)

private val YES_NO = listOf(FactOption("YES", "Yes"), FactOption("NO", "No"))

/**
 * Questions about the applicant's situation. Conditional requirements point at one of these,
 * so "only if married" is decided from the applicant's answer instead of a guess.
 */
enum class Fact(val question: String, val subject: String, val scope: FactScope, val options: List<FactOption>) {
    CIVIL_STATUS(
        "What is your civil status?", "civil status", FactScope.PROFILE,
        listOf(FactOption("SINGLE", "Single"), FactOption("MARRIED", "Married"), FactOption("WIDOWED", "Widowed"), FactOption("SEPARATED", "Separated or annulled")),
    ),
    EMPLOYMENT(
        "How do you earn a living?", "work", FactScope.PROFILE,
        listOf(FactOption("EMPLOYED", "Employed"), FactOption("SELF_EMPLOYED", "Self-employed"), FactOption("OFW", "Overseas Filipino worker"), FactOption("NOT_WORKING", "Not working")),
    ),
    AGE_GROUP(
        "How old are you?", "age", FactScope.PROFILE,
        listOf(FactOption("MINOR", "Under 18"), FactOption("ADULT", "18 to 59"), FactOption("SENIOR", "60 or older")),
    ),
    FOR_SOMEONE_ELSE("Are you getting this for someone else?", "getting it for someone else", FactScope.FOLDER, YES_NO),
    CORRECTING_RECORD("Are you correcting your name or date of birth?", "correcting a record", FactScope.FOLDER, YES_NO);

    fun label(value: String?): String? = options.firstOrNull { it.key == value }?.label

    companion object {
        fun of(key: String?): Fact? = entries.firstOrNull { it.name == key }
    }
}

/** A conditional requirement applies when the answer to [fact] is one of [values]. */
data class ConditionRule(val fact: Fact, val values: Set<String>) {
    /** "civil status is Married", "getting it for someone else: Yes" */
    fun describe(): String {
        val labels = fact.options.filter { it.key in values }.joinToString(" or ") { it.label }
        return if (fact.options.map { it.key } == listOf("YES", "NO")) "${fact.subject}: $labels" else "${fact.subject} is $labels"
    }

    fun matches(answer: String) = answer in values

    /** Stored as the fact's name and a comma-separated list of option keys. */
    fun encodeValues(): String = values.sorted().joinToString(",")

    companion object {
        fun decode(fact: String?, values: String?): ConditionRule? {
            val f = Fact.of(fact) ?: return null
            val v = values.orEmpty().split(',').map { it.trim() }.filter { k -> f.options.any { it.key == k } }.toSet()
            return if (v.isEmpty()) null else ConditionRule(f, v)
        }
    }
}

/** How a conditional requirement was decided for one applicant. */
enum class ConditionOutcome {
    /** Their answer says it applies. */
    APPLIES,
    /** Their answer says it doesn't. */
    DOES_NOT_APPLY,
    /** The question hasn't been answered yet, so it stays on the list to be safe. */
    UNANSWERED,
    /** They marked it "doesn't apply to me" themselves. */
    MARKED_BY_APPLICANT,
}
