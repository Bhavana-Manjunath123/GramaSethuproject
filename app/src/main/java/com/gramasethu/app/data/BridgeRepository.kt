package com.gramasethu.app.data

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.storage.FirebaseStorage

class BridgeRepository {
    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().reference
    private val storage = FirebaseStorage.getInstance().reference

    fun observeBridges(onResult: (List<Bridge>) -> Unit, onError: (String) -> Unit): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val bridges = snapshot.children.mapNotNull(Bridge::fromSnapshot)
                onResult(bridges.ifEmpty { SampleData.bridges })
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
                onResult(SampleData.bridges)
            }
        }
        database.child("bridges").addValueEventListener(listener)
        return listener
    }

    fun removeBridgeListener(listener: ValueEventListener) {
        database.child("bridges").removeEventListener(listener)
    }

    fun submitReport(
        bridge: Bridge,
        issue: String,
        imageUri: Uri?,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val reportRef = database.child("reports").push()
        val reportId = reportRef.key ?: System.currentTimeMillis().toString()

        if (imageUri == null) {
            saveReport(reportRef, bridge, issue, "", onComplete)
            return
        }

        val imageRef = storage.child("reports/$reportId.jpg")
        imageRef.putFile(imageUri)
            .continueWithTask { task ->
                if (!task.isSuccessful) throw task.exception ?: IllegalStateException("Upload failed")
                imageRef.downloadUrl
            }
            .addOnSuccessListener { downloadUri ->
                saveReport(reportRef, bridge, issue, downloadUri.toString(), onComplete)
            }
            .addOnFailureListener { onComplete(false, it.message) }
    }

    private fun saveReport(
        reportRef: com.google.firebase.database.DatabaseReference,
        bridge: Bridge,
        issue: String,
        imageUrl: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val report = Report(
            bridgeId = bridge.id,
            bridgeName = bridge.name,
            issue = issue,
            imageUrl = imageUrl,
            latitude = bridge.latitude,
            longitude = bridge.longitude,
            timestamp = System.currentTimeMillis(),
            userId = auth.currentUser?.uid
        )

        reportRef.setValue(report)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { onComplete(false, it.message) }
    }
}
