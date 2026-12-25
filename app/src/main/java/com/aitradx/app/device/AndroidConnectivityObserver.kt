package com.aitradx.app.device

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.aitradx.device.NetworkTransport

fun interface NetworkStateListener { fun onChanged(transports:Set<NetworkTransport>,validatedInternet:Boolean) }

/** Lifecycle-owned callback observer; it never polls the network. */
class AndroidConnectivityObserver(context:Context,private val listener:NetworkStateListener) {
 private val manager=context.applicationContext.getSystemService(ConnectivityManager::class.java)
 private val callback=object:ConnectivityManager.NetworkCallback() {
  override fun onAvailable(network:Network) = publish(network)
  override fun onCapabilitiesChanged(network:Network,networkCapabilities:NetworkCapabilities) = publish(network,networkCapabilities)
  override fun onLost(network:Network) { publish(manager.activeNetwork) }
 }
 private var registered=false
 @Synchronized fun start() { if(registered) return; manager.registerNetworkCallback(NetworkRequest.Builder().build(),callback); registered=true; publish(manager.activeNetwork) }
 @Synchronized fun stop() { if(!registered) return; runCatching{manager.unregisterNetworkCallback(callback)}; registered=false }
 private fun publish(network:Network?,known:NetworkCapabilities?=null) {
  val c=known ?: network?.let(manager::getNetworkCapabilities)
  val t=buildSet {
   if(c?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true) add(NetworkTransport.WIFI)
   if(c?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)==true) add(NetworkTransport.CELLULAR)
   if(c?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)==true) add(NetworkTransport.ETHERNET)
   if(c?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)==true) add(NetworkTransport.VPN)
   if(isEmpty() && c!=null) add(NetworkTransport.OTHER)
  }
  val valid=c?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
  listener.onChanged(t,valid)
 }
}
