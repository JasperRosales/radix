package com.radix.data.repo

import com.radix.data.db.Database
import com.radix.domain.model.Role

/** One completed questionnaire. */
data class EvaluationRow(val id: Long, val userId: Long?, val role: Role, val comment: String?, val at: Long, val scores: Map<String, Int>)

interface EvaluationRepository {
    /** Saves a response, replacing the person's earlier one so each respondent counts once. */
    fun submit(userId: Long, role: Role, scores: Map<String, Int>, comment: String?, at: Long): Long
    fun all(): List<EvaluationRow>
    fun latestFor(userId: Long): EvaluationRow?
}

class SqliteEvaluationRepository(private val db: Database) : EvaluationRepository {
    override fun submit(userId: Long, role: Role, scores: Map<String, Int>, comment: String?, at: Long): Long = db.transaction {
        db.update("DELETE FROM evaluations WHERE user_id = ?", userId)
        val id = db.insert("INSERT INTO evaluations(user_id, role, comment, at) VALUES(?,?,?,?)", userId, role, comment?.trim()?.ifBlank { null }, at)
        scores.forEach { (item, score) -> db.update("INSERT INTO evaluation_answers(evaluation_id, item, score) VALUES(?,?,?)", id, item, score) }
        id
    }

    override fun all(): List<EvaluationRow> {
        val answers = db.query("SELECT * FROM evaluation_answers") { Triple(it.long("evaluation_id"), it.string("item"), it.int("score")) }
            .groupBy({ it.first }, { it.second to it.third })
        return db.query("SELECT * FROM evaluations ORDER BY at") {
            EvaluationRow(it.long("id"), it.longOrNull("user_id"), it.enum("role"), it.stringOrNull("comment"), it.long("at"), emptyMap())
        }.map { it.copy(scores = answers[it.id].orEmpty().toMap()) }
    }

    override fun latestFor(userId: Long) = all().lastOrNull { it.userId == userId }
}
