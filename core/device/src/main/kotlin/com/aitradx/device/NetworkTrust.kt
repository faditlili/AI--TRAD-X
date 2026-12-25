package com.aitradx.device
enum class NetworkTrust { OFFLINE,UNVALIDATED,VALIDATED }
object NetworkTrustClassifier {
 fun classify(hasActiveTransport:Boolean,hasInternet:Boolean,validated:Boolean):NetworkTrust=when {
  !hasActiveTransport || !hasInternet -> NetworkTrust.OFFLINE
  validated -> NetworkTrust.VALIDATED
  else -> NetworkTrust.UNVALIDATED
 }
}
