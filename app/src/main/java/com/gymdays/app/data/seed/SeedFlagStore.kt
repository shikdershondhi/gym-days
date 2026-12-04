package com.gymdays.app.data.seed

interface SeedFlagStore {
    suspend fun isSeeded(): Boolean

    suspend fun markSeeded()
}
