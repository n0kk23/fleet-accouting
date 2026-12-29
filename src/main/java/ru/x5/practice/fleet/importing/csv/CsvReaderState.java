package ru.x5.practice.fleet.importing.csv;

public sealed interface CsvReaderState {

    record Start() implements CsvReaderState {}

    record Unquoted() implements CsvReaderState {}

    record Quoted() implements CsvReaderState {}

    record Closed() implements CsvReaderState {}
}
