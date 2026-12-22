package com.personal.springlessons.component.event;

import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.personal.springlessons.config.AppPropertiesConfig;
import com.personal.springlessons.model.csv.DiscardedItemCsv;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;

@SpringBootTest
class DuplicatedBarcodeEventTest {

  @Autowired
  private ApplicationEventPublisher eventPublisher;

  @Autowired
  private AppPropertiesConfig appPropertiesConfig;

  private DiscardedItemCsv data;

  @BeforeEach
  void init() {
    this.data = new DiscardedItemCsv();
    this.data.setIdOrderItems("id-order-item");
    this.data.setIdOrderItemsOriginal("id-order-items-original");
    this.data.setPrice(new BigDecimal("9999.99"));
    this.data.setIdItem("id-item");
    this.data.setBarcode("barcode");
    this.data.setName("name");
  }

  @AfterEach
  void tearDown() throws IOException {
    List<Path> list =
        Files.list(Paths.get(this.appPropertiesConfig.getCsvMetadata().getCsvDir())).toList();
    for (Path p : list) {
      Files.delete(p);
    }
  }

  @Test
  void givenEvent_whenDuplicatedBarcodeEvent_thenCreateFile() {
    this.eventPublisher.publishEvent(this.data);
    String baseName = this.data.getIdOrderItems() + "_" + this.data.getBarcode() + "_";
    Path path = Paths.get(this.appPropertiesConfig.getCsvMetadata().getCsvDir());
    await().atMost(10, TimeUnit.SECONDS)
        .until(() -> Files.list(path).anyMatch(p -> p.getFileName().toString().startsWith(baseName)
            && p.getFileName().toString().endsWith(".csv")));
  }

  @Test
  void givenSameOrderAndBarcodeTwice_whenDuplicatedBarcodeEvent_thenCreateTwoFiles() {
    this.eventPublisher.publishEvent(this.data);
    this.eventPublisher.publishEvent(this.data);
    String baseName = this.data.getIdOrderItems() + "_" + this.data.getBarcode() + "_";
    await().atMost(10, TimeUnit.SECONDS).until(() -> this.countFiles(baseName) == 2);
  }

  private long countFiles(String baseName) throws IOException {
    Path path = Paths.get(this.appPropertiesConfig.getCsvMetadata().getCsvDir());
    try (Stream<Path> files = Files.list(path)) {
      return files.map(p -> p.getFileName().toString())
          .filter(name -> name.startsWith(baseName) && name.endsWith(".csv")).count();
    }
  }
}
