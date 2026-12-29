package ru.x5.practice.fleet.importing;

import ru.x5.practice.fleet.dataset.Dataset;

public interface ImportService {
    ImportResult load(Dataset dataset, byte[] bytes);
}
