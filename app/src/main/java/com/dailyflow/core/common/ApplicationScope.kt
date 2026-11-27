package com.dailyflow.core.common

import javax.inject.Qualifier

/** Process-lifetime coroutine scope for work that must outlive any screen (receivers, coordinator). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
