package unitTests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import dk.kea.library.client.HttpOpenLibraryClient;
import dk.kea.library.client.HttpOpenLibraryClient.SearchDoc;
import dk.kea.library.client.HttpOpenLibraryClient.SearchResponse;
import dk.kea.library.client.HttpOpenLibraryClient.WorkResponse;
import dk.kea.library.client.OpenLibraryBook;
import dk.kea.library.exception.OpenLibraryUnavailableException;

public class HttpOpenLibraryClientTest {

    private RestClient restClient;
    private HttpOpenLibraryClient client;

    @BeforeEach
    void setUp() {
        restClient = mock(RestClient.class, RETURNS_DEEP_STUBS);
        RestClient.Builder builder = mock(RestClient.Builder.class, RETURNS_SELF);
        when(builder.build()).thenReturn(restClient);
        client = new HttpOpenLibraryClient(builder, "http://test");
    }

    private void respondWith(SearchResponse response) {
        when(restClient.get().uri(anyString(), any(Object[].class)).retrieve().body(SearchResponse.class))
                .thenReturn(response);
    }

    @Test
    void searchNullResponseReturnsEmptyListTest() {
        respondWith(null);

        assertTrue(client.search("tolkien", 20).isEmpty());
    }

    @Test
    void searchNullDocsReturnsEmptyListTest() {
        respondWith(new SearchResponse(null));

        assertTrue(client.search("tolkien", 20).isEmpty());
    }

    @Test
    void searchDocWithoutAuthorsReturnsBookWithEmptyAuthorsTest() {
        respondWith(new SearchResponse(List.of(new SearchDoc("/works/OL1W", "The Hobbit", null, 1937))));

        OpenLibraryBook book = client.search("hobbit", 20).get(0);

        assertEquals("OL1W", book.workId());
        assertTrue(book.authors().isEmpty());
    }

    @Test
    void searchRestClientFailsUnavailableExceptionTest() {
        when(restClient.get().uri(anyString(), any(Object[].class)).retrieve().body(SearchResponse.class))
                .thenThrow(new RestClientException("down"));

        assertThrows(OpenLibraryUnavailableException.class, () -> client.search("tolkien", 20));
    }

    @Test
    void searchKeyWithWorksPrefixStripsPrefixTest() {
        respondWith(new SearchResponse(List.of(new SearchDoc("/works/OL45883W", "The Hobbit", null, null))));

        assertEquals("OL45883W", client.search("hobbit", 20).get(0).workId());
    }

    @Test
    void searchKeyWithoutWorksPrefixReturnsKeyUnchangedTest() {
        respondWith(new SearchResponse(List.of(new SearchDoc("OL45883W", "The Hobbit", null, null))));

        assertEquals("OL45883W", client.search("hobbit", 20).get(0).workId());
    }

    @Test
    void searchNullKeyReturnsNullWorkIdTest() {
        respondWith(new SearchResponse(List.of(new SearchDoc(null, "The Hobbit", null, null))));

        assertNull(client.search("hobbit", 20).get(0).workId());
    }

    private void whenFindWork(WorkResponse response) {
        when(restClient.get().uri(anyString(), any(Object[].class)).retrieve().body(WorkResponse.class))
                .thenReturn(response);
    }

    @Test
    void findWorkNullResponseReturnsEmptyTest() {
        whenFindWork(null);

        assertTrue(client.findWork("OL1W").isEmpty());
    }

    @Test
    void findWorkNullTitleReturnsEmptyTest() {
        whenFindWork(new WorkResponse(null));

        assertTrue(client.findWork("OL1W").isEmpty());
    }

    @Test
    void findWorkTitlePresentReturnsBookTest() {
        whenFindWork(new WorkResponse("The Hobbit"));

        assertEquals("The Hobbit", client.findWork("OL1W").get().title());
    }

    @Test
    void findWorkNotFoundReturnsEmptyTest() {
        when(restClient.get().uri(anyString(), any(Object[].class)).retrieve().body(WorkResponse.class))
                .thenThrow(mock(HttpClientErrorException.NotFound.class));

        assertTrue(client.findWork("OL1W").isEmpty());
    }

    @Test
    void findWorkRestClientFailsUnavailableExceptionTest() {
        when(restClient.get().uri(anyString(), any(Object[].class)).retrieve().body(WorkResponse.class))
                .thenThrow(new RestClientException("down"));

        assertThrows(OpenLibraryUnavailableException.class, () -> client.findWork("OL1W"));
    }
}
