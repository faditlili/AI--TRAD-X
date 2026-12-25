package com.aitradx.storage
data class BackupChecksum(val algorithm:String,val value:String) {
 init { require(algorithm=="SHA-256" && value.matches(Regex("[a-fA-F0-9]{64}"))) }
}
