package com.example.hkautobook.parser

/**
 * 通知解析結果 DTO
 */
data class ParsedTransaction(
    val amount: Double,
    val currency: String,
    val type: String, // "EXPENSE" or "INCOME"
    val merchant: String,
    val category: String,
    val note: String = "",
    val ruleName: String = "Generic"
)
