package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

  @Query("SELECT * FROM projects ORDER BY isFavorite DESC, lastModifiedAt DESC")
  fun getAllProjects(): Flow<List<ProjectEntity>>

  @Query("SELECT COUNT(*) FROM projects")
  suspend fun getProjectCount(): Int

  @Query("SELECT * FROM projects WHERE id = :id")
  suspend fun getProjectById(id: Long): ProjectEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertProject(project: ProjectEntity): Long

  @Update
  suspend fun updateProject(project: ProjectEntity)

  @Query("DELETE FROM projects WHERE id = :id")
  suspend fun deleteProjectById(id: Long)

  @Query("UPDATE projects SET name = :newName, lastModifiedAt = :modifiedAt WHERE id = :id")
  suspend fun renameProject(id: Long, newName: String, modifiedAt: Long = System.currentTimeMillis())

  @Query("UPDATE projects SET isFavorite = :isFavorite WHERE id = :id")
  suspend fun setFavorite(id: Long, isFavorite: Boolean)
}
