package com.sofi.book.reader.epub

import com.sofi.book.reader.api.ReaderEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
abstract class EpubReaderModule {

    @Binds
    @IntoSet
    abstract fun bindEpubEngine(engine: EpubReaderEngine): ReaderEngine
}
