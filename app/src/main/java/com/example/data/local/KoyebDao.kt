package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KoyebDao {
  @Query("SELECT * FROM koyeb_accounts ORDER BY isActive DESC, createdAt DESC")
  fun observeAccounts(): Flow<List<AccountEntity>>

  @Query("SELECT * FROM koyeb_accounts WHERE isActive = 1 LIMIT 1")
  fun observeActiveAccount(): Flow<AccountEntity?>

  @Query("SELECT * FROM koyeb_accounts WHERE id = :id LIMIT 1")
  suspend fun getAccountById(id: Long): AccountEntity?

  @Query("SELECT COUNT(*) FROM koyeb_accounts")
  suspend fun getAccountCount(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAccount(account: AccountEntity): Long

  @Update
  suspend fun updateAccount(account: AccountEntity)

  @Query("UPDATE koyeb_accounts SET isActive = 0")
  suspend fun clearActiveAccount()

  @Query("UPDATE koyeb_accounts SET isActive = 1 WHERE id = :id")
  suspend fun markActiveAccount(id: Long)

  @Transaction
  suspend fun setActiveAccount(id: Long) {
    clearActiveAccount()
    markActiveAccount(id)
  }

  @Query("DELETE FROM koyeb_accounts WHERE id = :id")
  suspend fun deleteAccountById(id: Long)

  @Query("SELECT * FROM koyeb_accounts ORDER BY createdAt DESC LIMIT 1")
  suspend fun getMostRecentAccount(): AccountEntity?

  @Query(
    "SELECT * FROM command_history WHERE accountId = :accountId " +
      "ORDER BY isPinned DESC, usedAt DESC LIMIT 40"
  )
  fun observeCommandHistory(accountId: Long): Flow<List<CommandHistoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCommandHistory(entry: CommandHistoryEntity): Long

  @Query("DELETE FROM command_history WHERE accountId = :accountId AND command = :command AND isPinned = 0")
  suspend fun removeDuplicateCommand(accountId: Long, command: String)

  @Query("DELETE FROM command_history WHERE id = :id")
  suspend fun deleteCommandHistory(id: Long)
}
