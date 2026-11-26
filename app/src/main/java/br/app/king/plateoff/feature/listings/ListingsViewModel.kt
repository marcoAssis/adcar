package br.app.king.plateoff.feature.listings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.app.king.plateoff.core.listing.Listing
import br.app.king.plateoff.core.listing.ListingFormat
import br.app.king.plateoff.core.listing.ListingGoal
import br.app.king.plateoff.core.listing.ListingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ListingsState(val loading: Boolean = true, val listings: List<Listing> = emptyList())

class ListingsViewModel(app: Application) : AndroidViewModel(app) {
    val repository = ListingRepository(app)
    private val _state = MutableStateFlow(ListingsState())
    val state: StateFlow<ListingsState> = _state.asStateFlow()

    fun refresh() = viewModelScope.launch {
        val list = withContext(Dispatchers.IO) { repository.list() }
        _state.value = ListingsState(loading = false, listings = list)
    }

    fun create(goal: ListingGoal = ListingGoal.FULL, onCreated: (String) -> Unit) = viewModelScope.launch {
        val listing = withContext(Dispatchers.IO) { repository.create(ListingFormat.defaultCurrency(), goal = goal) }
        onCreated(listing.id)
    }

    fun delete(id: String) = viewModelScope.launch {
        withContext(Dispatchers.IO) { repository.delete(id) }
        refresh()
    }
}
