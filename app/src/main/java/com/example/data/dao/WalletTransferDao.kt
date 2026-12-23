package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entity.WalletTransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletTransferDao {
    @Query("SELECT * FROM wallet_transfers ORDER BY timestampMillis DESC, id DESC")
    fun observeAll(): Flow<List<WalletTransferEntity>>

    @Query("SELECT * FROM wallet_transfers ORDER BY timestampMillis DESC, id DESC")
    suspend fun getAll(): List<WalletTransferEntity>

    @Query("SELECT * FROM wallet_transfers WHERE id = :id")
    suspend fun getById(id: Long): WalletTransferEntity?

    @Query("UPDATE wallet_transfers SET fromWalletId = :newWalletId WHERE fromWalletId = :oldWalletId")
    suspend fun reassignFromWallet(oldWalletId: Long, newWalletId: Long)

    @Query("UPDATE wallet_transfers SET toWalletId = :newWalletId WHERE toWalletId = :oldWalletId")
    suspend fun reassignToWallet(oldWalletId: Long, newWalletId: Long)

    @Query("DELETE FROM wallet_transfers WHERE fromWalletId = toWalletId")
    suspend fun deleteSelfTransfers()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transfer: WalletTransferEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transfers: List<WalletTransferEntity>)

    @Query("DELETE FROM wallet_transfers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM wallet_transfers")
    suspend fun deleteAll()
}
