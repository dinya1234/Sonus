package sonus.android.domain

import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertPage

object ConcertListReducer {

    fun append(current: List<Concert>, page: ConcertPage): List<Concert> {
        if (page.page <= 0) return page.items
        val seen = current.map { it.id }.toHashSet()
        return current + page.items.filter { seen.add(it.id) }
    }
}
