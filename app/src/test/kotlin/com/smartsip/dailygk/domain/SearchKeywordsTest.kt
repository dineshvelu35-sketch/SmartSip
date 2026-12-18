package com.smartsip.dailygk.domain

import com.google.common.truth.Truth.assertThat
import com.smartsip.dailygk.data.repository.ContentRepository
import org.junit.Test

class SearchKeywordsTest {
    @Test
    fun natural_question_becomes_keywords() {
        assertThat(ContentRepository.keywords("What is capital of Russia?")).containsExactly("capital", "russia")
    }

    @Test
    fun every_keyword_is_required() {
        val q = ContentRepository.keywordQuery("facts", listOf("textEn"), "capital of Russia", "id")!!
        assertThat(q.sql).isEqualTo("SELECT * FROM facts WHERE (textEn LIKE ?) AND (textEn LIKE ?) ORDER BY id LIMIT 50")
        assertThat(q.argCount).isEqualTo(2)
    }

    @Test
    fun query_of_only_question_words_falls_back() {
        assertThat(ContentRepository.keywordQuery("facts", listOf("textEn"), "what is the", "id")).isNull()
    }
}
