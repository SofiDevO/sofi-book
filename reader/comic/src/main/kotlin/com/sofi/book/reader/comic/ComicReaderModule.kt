package com.sofi.book.reader.comic

import com.sofi.book.reader.api.ReaderEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
abstract class ComicReaderModule {

    @Binds
    @IntoSet
    abstract fun bindComicEngine(engine: ComicReaderEngine): ReaderEngine
}
