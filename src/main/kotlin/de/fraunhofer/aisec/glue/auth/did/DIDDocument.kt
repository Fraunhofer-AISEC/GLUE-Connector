package de.fraunhofer.aisec.glue.auth.did

data class DIDDocument(val id: String, val verificationMethods: List<VerificationMethod>)
