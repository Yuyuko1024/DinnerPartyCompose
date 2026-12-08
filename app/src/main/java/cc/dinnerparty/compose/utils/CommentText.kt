package cc.dinnerparty.compose.utils

/**
 * 评论的文本规则，与后端 `POST /comments` 的规整保持一致：
 * 换行和连续空白折成一个空格，按码位计数（emoji 算一个）。
 */
object CommentText {

    /** 规整后的上限 */
    const val MaxLength = 200

    /** 去掉所有空白后至少这么长 */
    const val MinLength = 2

    private val Whitespace = Regex("\\s+")
    private val AllWhitespace = Regex("\\s")

    /** 折空白并去首尾 */
    fun normalize(value: String?): String = (value ?: "").replace(Whitespace, " ").trim()

    /** 按码位的字数 */
    fun length(value: String?): Int {
        val text = normalize(value)
        return text.codePointCount(0, text.length)
    }

    /** 提交不了的原因 */
    fun problem(value: String?): CommentProblem? {
        val text = normalize(value)
        val dense = text.replace(AllWhitespace, "")
        if (dense.codePointCount(0, dense.length) < MinLength) return CommentProblem.TooShort
        if (length(text) > MaxLength) return CommentProblem.TooLong
        return null
    }
}

/** 评论内容不合规的两类原因 */
enum class CommentProblem {
    TooShort,
    TooLong,
}
