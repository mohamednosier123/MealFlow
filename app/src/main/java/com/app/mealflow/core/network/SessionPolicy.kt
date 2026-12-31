package com.app.mealflow.core.network

/** Only these answers to a refresh call mean the server refused the session; anything else can be retried. */
fun refreshRefused(code: Int): Boolean = code == 400 || code == 401 || code == 403
