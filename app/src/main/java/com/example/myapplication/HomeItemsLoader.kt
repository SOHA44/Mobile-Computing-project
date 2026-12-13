
package com.example.myapplication

class HomeItemsLoader(private val itemsDao: ItemsDao) {
    suspend fun load(userId: Int, filterType: String, searchText: String = ""): List<Items> {
        val query = searchText.trim()

        if (query.isNotEmpty()) {
            return itemsDao.searchItems(query)
        }

        return when (filterType) {
            "MY_LOST" -> itemsDao.getMyLostItems(userId)
            "MY_FOUND" -> itemsDao.getMyFoundItems(userId)
            "ALL_FOUND" -> itemsDao.getAllFoundItems()
            "ALL_LOST" -> itemsDao.getAllLostItems()
            else -> itemsDao.getAllItems()
        }
    }
}
