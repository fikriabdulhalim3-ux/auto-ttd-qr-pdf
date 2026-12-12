package com.example.esignqr.data

data class SignatureProfile(
    val id: String,
    val fullName: String,
    val signaturePath: String,
    val qrPath: String,
    val qrPayload: String,
    val inkColorHex: Long,
    val createdAt: Long
)
