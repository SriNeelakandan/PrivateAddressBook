package com.privateaddressbook.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity
data class Contact(
    @PrimaryKey(autoGenerate = true) val contactId: Long = 0,
    val name: String,
    val relationship: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isFavourite: Boolean = false
)

@Entity(
    foreignKeys = [ForeignKey(entity = Contact::class, parentColumns = ["contactId"],
        childColumns = ["contactId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("contactId"), Index("normalizedPhoneNumber")]
)
data class ContactPhoneNumber(
    @PrimaryKey(autoGenerate = true) val phoneId: Long = 0,
    val contactId: Long,
    val phoneNumber: String,
    val normalizedPhoneNumber: String,
    val label: String = "Mobile",
    val isPrimary: Boolean = false
)

data class ContactWithPhones(
    @Embedded val contact: Contact,
    @Relation(parentColumn = "contactId", entityColumn = "contactId")
    val phones: List<ContactPhoneNumber>
)

@Dao
abstract class ContactDao {
    @Transaction @Query("SELECT * FROM Contact")
    abstract fun observeAll(): Flow<List<ContactWithPhones>>
    @Insert abstract suspend fun insert(c: Contact): Long
    @Update abstract suspend fun update(c: Contact)
    @Delete abstract suspend fun delete(c: Contact)
    @Insert abstract suspend fun insertPhones(p: List<ContactPhoneNumber>)
    @Query("DELETE FROM ContactPhoneNumber WHERE contactId = :id")
    abstract suspend fun deletePhones(id: Long)

    @Transaction
    open suspend fun importAll(cards: List<VCard>) {
        cards.forEach { save(Contact(name = it.name, relationship = it.relationship), it.numbers) }
    }

    @Transaction
    open suspend fun save(c: Contact, numbers: List<String>) {
        val id = if (c.contactId == 0L) insert(c) else c.contactId.also { update(c) }
        deletePhones(id)
        insertPhones(numbers.mapIndexed { i, n ->
            ContactPhoneNumber(contactId = id, phoneNumber = n,
                normalizedPhoneNumber = normalize(n), isPrimary = i == 0)
        })
    }
}

fun normalize(n: String): String =
    (if (n.trim().startsWith("+")) "+" else "") + n.filter { it.isDigit() }

@Database(entities = [Contact::class, ContactPhoneNumber::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contacts(): ContactDao
}
