package com.example.cityslagalica.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PoiDao {
    @Query("SELECT * FROM pois ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PoiEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(poi: PoiEntity): Long

    @Update
    suspend fun update(poi: PoiEntity)

    @Delete
    suspend fun delete(poi: PoiEntity)

    @Query("SELECT * FROM pois WHERE id = :id")
    suspend fun getById(id: Long): PoiEntity?
}

