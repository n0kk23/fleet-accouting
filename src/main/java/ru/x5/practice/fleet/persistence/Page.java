package ru.x5.practice.fleet.persistence;

import java.util.List;

public record Page<T>(List<T> items, long total, int limit, long offset) {}
