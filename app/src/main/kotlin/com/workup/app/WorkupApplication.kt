package com.workup.app

import android.app.Application
import com.workup.app.data.SqliteWorkupStorage
import com.workup.app.data.WorkupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi

/**
 * Process-scoped application container that owns the single local SQLite database
 * and repository instance across Activity configuration changes and background workers.
 */
class WorkupApplication : Application() {
  val storage: SqliteWorkupStorage by lazy { SqliteWorkupStorage(this) }

  @OptIn(ExperimentalCoroutinesApi::class)
  val repository: WorkupRepository by lazy {
    WorkupRepository(
      storage = storage,
      ioDispatcher = Dispatchers.IO.limitedParallelism(1),
    )
  }
}
