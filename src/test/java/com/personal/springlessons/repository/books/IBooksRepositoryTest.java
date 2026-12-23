package com.personal.springlessons.repository.books;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.personal.springlessons.model.entity.books.BooksEntity;
import com.personal.springlessons.model.lov.Channel;
import com.personal.springlessons.model.lov.Genre;
import com.personal.springlessons.util.Constants;
import com.personal.springlessons.util.Methods;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;

@SpringBootTest
class IBooksRepositoryTest {

  @Autowired
  private IBooksRepository bookRepository;

  private static final int TOTAL = 5;

  @BeforeEach
  void init() {
    List<BooksEntity> bookEntities = new ArrayList<>(TOTAL);
    for (int i = 0; i < TOTAL; i++) {
      BooksEntity bookEntity = new BooksEntity();
      bookEntity.setName("Repository-Book-Name-" + i);
      bookEntity.setPublicationDate(LocalDate.now());
      bookEntity.setNumberOfPages(i + 1);
      bookEntity.setChannel(Channel.NA);
      bookEntity.setGenre(Genre.NA);
      bookEntities.add(bookEntity);
    }
    this.bookRepository.saveAllAndFlush(bookEntities);
  }

  @AfterEach
  void tearDown() {
    this.bookRepository.deleteAll();
  }

  @Test
  void givenExistentBook_whenFindByNameAndPublicationDateAndNumberOfPages_thenBookIsRetrieved() {
    String name = "Repository-Book-Name-0";
    LocalDate publicationDate = LocalDate.now();
    Optional<BooksEntity> result =
        this.bookRepository.findByNameAndPublicationDateAndNumberOfPages(name, publicationDate, 1);
    assertTrue(result.isPresent());
    assertNotNull(result.get().getId());
    assertEquals(name, result.get().getName());
    assertEquals(publicationDate, result.get().getPublicationDate());
    assertNotNull(result.get().getCreatedAt());
    assertNotNull(result.get().getUpdatedAt());
    assertFalse(result.get().getUpdatedAt().isBefore(result.get().getCreatedAt()));
  }

  @Test
  void givenNonExistentBook_whenFindByNameAndPublicationDateAndNumberOfPages_thenNotFound() {
    String name = "Non existent Book";
    LocalDate publicationDate = LocalDate.now();
    Optional<BooksEntity> result =
        this.bookRepository.findByNameAndPublicationDateAndNumberOfPages(name, publicationDate, 0);
    assertFalse(result.isPresent());
  }

  @Test
  void givenExistentBook_whenExistsByNameAndPublicationDateAndNumberOfPages_thenTrue() {
    assertTrue(this.bookRepository.existsByNameAndPublicationDateAndNumberOfPages(
        "Repository-Book-Name-0", LocalDate.now(), 1));
  }

  @Test
  void givenOtherNumberOfPages_whenExistsByNameAndPublicationDateAndNumberOfPages_thenFalse() {
    assertFalse(this.bookRepository.existsByNameAndPublicationDateAndNumberOfPages(
        "Repository-Book-Name-0", LocalDate.now(), 2));
  }

  @Test
  void givenDuplicatedBook_whenSave_thenViolateTheBooksUniqueConstraint() {
    BooksEntity duplicated = new BooksEntity();
    duplicated.setName("Repository-Book-Name-0");
    duplicated.setPublicationDate(LocalDate.now());
    duplicated.setNumberOfPages(1);
    duplicated.setChannel(Channel.NA);
    duplicated.setGenre(Genre.NA);

    DataIntegrityViolationException exception = assertThrows(DataIntegrityViolationException.class,
        () -> this.bookRepository.saveAndFlush(duplicated));

    // The name in the Flyway migration must match the one the books advice maps to 409.
    assertTrue(Methods.isConstraintViolation(exception, Constants.DB_CONSTRAINT_UK_BOOKS));
  }
}
