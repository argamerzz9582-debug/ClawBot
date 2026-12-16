package com.clawbot.ai.assists.api.bean

/**
 * {
 *   "code": "200",
 *   "message": "Successful operation",
 *   "result": {
 *     "message": "Hello! I'm doing well, thank you for asking. How can I help you today?"
 *   }
 * }
 */
data class LMBean( val code: String, val message: String, val result: ResultBean)
data class ResultBean( val message: String)


