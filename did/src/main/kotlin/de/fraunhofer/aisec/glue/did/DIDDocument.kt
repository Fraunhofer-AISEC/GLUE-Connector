package de.fraunhofer.aisec.glue.did

data class DIDDocument(val id: String, val verificationMethods: List<VerificationMethod>)
