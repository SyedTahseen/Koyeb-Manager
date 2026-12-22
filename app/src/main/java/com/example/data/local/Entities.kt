package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "koyeb_accounts")
data class AccountEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val label: String,
  val encryptedToken: String,
  val tokenHint: String,
  val orgId: String = "",
  val orgName: String = "",
  val orgPlan: String = "",
  val isActive: Boolean = false,
  val lastVerifiedAt: Long = 0L,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val accountId: Long,
  val command: String,
  val label: String = "",
  val isPinned: Boolean = false,
  val usedAt: Long = System.currentTimeMillis(),
)
