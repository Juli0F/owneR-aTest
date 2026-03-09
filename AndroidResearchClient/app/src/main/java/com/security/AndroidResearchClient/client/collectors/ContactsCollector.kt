package com.security.AndroidResearchClient.client.collectors

import android.content.Context
import android.provider.ContactsContract
import org.json.JSONArray
import org.json.JSONObject

object ContactsCollector {

    fun collect(context: Context): String {
        val jsonArray = JSONArray()

        val cursor = context.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            null, null, null, null
        ) ?: return "error: could not query contacts"

        cursor.use { c ->
            val idIdx = c.getColumnIndex(ContactsContract.Contacts._ID)
            val nameIdx = c.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
            val hasPhoneIdx = c.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)

            while (c.moveToNext()) {
                val contactId = c.getString(idIdx) ?: continue
                val name = c.getString(nameIdx) ?: "Unknown"
                val hasPhone = c.getInt(hasPhoneIdx) > 0

                val contact = JSONObject()
                contact.put("name", name)

                // Get phone numbers
                if (hasPhone) {
                    val phones = JSONArray()
                    val phoneCursor = context.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        null,
                        "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                        arrayOf(contactId),
                        null
                    )
                    phoneCursor?.use { pc ->
                        val numberIdx = pc.getColumnIndex(
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                        )
                        while (pc.moveToNext()) {
                            val number = pc.getString(numberIdx)
                            if (number != null) phones.put(number)
                        }
                    }
                    contact.put("phones", phones)
                }

                // Get emails
                val emails = JSONArray()
                val emailCursor = context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                    null,
                    "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
                    arrayOf(contactId),
                    null
                )
                emailCursor?.use { ec ->
                    val emailIdx = ec.getColumnIndex(
                        ContactsContract.CommonDataKinds.Email.ADDRESS
                    )
                    while (ec.moveToNext()) {
                        val email = ec.getString(emailIdx)
                        if (email != null) emails.put(email)
                    }
                }
                if (emails.length() > 0) {
                    contact.put("emails", emails)
                }

                jsonArray.put(contact)
            }
        }

        return jsonArray.toString()
    }
}
