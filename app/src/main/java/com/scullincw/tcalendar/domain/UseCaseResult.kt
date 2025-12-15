package com.scullincw.tcalendar.domain

sealed class UseCaseResult<out T> {
    data class Success<T>(val value: T) : UseCaseResult<T>()
    data class Error(val message: String) : UseCaseResult<Nothing>()
}


