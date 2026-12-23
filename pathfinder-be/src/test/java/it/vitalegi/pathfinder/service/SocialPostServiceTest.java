package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.PostFilter;
import it.vitalegi.pathfinder.constant.PostStatus;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.CreateSocialPostRequest;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.MediaTagValueDto;
import it.vitalegi.pathfinder.dto.SocialPostDto;
import it.vitalegi.pathfinder.dto.UpdateSocialPostRequest;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Post per i social (issue #76): insieme ordinato di media con titolo, didascalia, data, stato e tag. */
@QuarkusTest
class SocialPostServiceTest {

    @Inject
    SocialPostService socialPostService;
    @Inject
    MediaService mediaService;
    @Inject
    MediaTrashService mediaTrashService;
    @Inject
    MediaUtil mediaUtil;

    @AfterEach
    void cleanup() {
        mediaUtil.cleanup();
    }

    @Test
    void create_keepsTheOrderAndStartsAsDraftWithTheCommonTags() {
        var album = mediaUtil.insertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
        var person = mediaUtil.insertTag(TagSourceType.USER, "Persone", "Persona");
        var exif = mediaUtil.insertTag(TagSourceType.FILE_METADATA, "EXIF", "model");
        var a = mediaUtil.insertMedia();
        var b = mediaUtil.insertMedia();
        for (var m : List.of(a, b)) {
            mediaUtil.insertMediaTagValue(m, album, MediaTagValueType.AUTOMATIC, "Valmalenco");
            mediaUtil.insertMediaTagValue(m, exif, MediaTagValueType.AUTOMATIC, "iPhone");
        }
        mediaUtil.insertMediaTagValue(a, person, MediaTagValueType.USER_INPUT, "Marco");

        var post = socialPostService.create(new CreateSocialPostRequest(null, List.of(b, a, b)));

        assertEquals(List.of(b, a), ids(post.media()));
        assertEquals(PostStatus.DRAFT, post.status());
        // L'album è comune, la persona no, gli EXIF non diventano tag del post
        assertEquals(List.of(new MediaTagValueDto(album, "Valmalenco")), post.tags());
        // Senza titolo: l'album comune
        assertEquals("Valmalenco", post.title());
        assertEquals("", post.caption());
    }

    @Test
    void create_withoutCommonAlbum_usesTheDefaultTitle() {
        var post = socialPostService.create(new CreateSocialPostRequest("  ", List.of(mediaUtil.insertMedia())));

        assertEquals("Nuovo post", post.title());
    }

    @Test
    void create_withoutMedia_isRejected() {
        assertThrows(BadRequestException.class, () -> socialPostService.create(new CreateSocialPostRequest("x", List.of())));
    }

    @Test
    void update_replacesFieldsOrderAndTags() {
        var album = mediaUtil.insertTag(TagSourceType.FOLDER_PATH, "Etichetta", "Album");
        var a = mediaUtil.insertMedia();
        var b = mediaUtil.insertMedia();
        var c = mediaUtil.insertMedia();
        var post = socialPostService.create(new CreateSocialPostRequest("Estate", List.of(a, b)));

        var updated = socialPostService.update(post.postId(), new UpdateSocialPostRequest("Estate 2025", "Ciao", LocalDate.of(2025, 8, 1), PostStatus.READY, List.of(new MediaTagValueDto(album, "Valmalenco")), List.of(c, b)));

        assertEquals("Estate 2025", updated.title());
        assertEquals("Ciao", updated.caption());
        assertEquals(LocalDate.of(2025, 8, 1), updated.publishDate());
        assertEquals(PostStatus.READY, updated.status());
        assertEquals(List.of(new MediaTagValueDto(album, "Valmalenco")), updated.tags());
        assertEquals(List.of(c, b), ids(updated.media()));
        assertEquals(updated, socialPostService.get(post.postId()));
    }

    @Test
    void update_withoutTitle_isRejected() {
        var post = socialPostService.create(new CreateSocialPostRequest("x", List.of(mediaUtil.insertMedia())));

        assertThrows(BadRequestException.class, () -> socialPostService.update(post.postId(), new UpdateSocialPostRequest(" ", "", null, PostStatus.DRAFT, List.of(), List.of())));
    }

    @Test
    void get_unknownPost_isNotFound() {
        assertThrows(NotFoundException.class, () -> socialPostService.get(UUID.randomUUID()));
    }

    @Test
    void trash_hidesTheMediaAndRestoreBringsItBackInTheSamePosition() {
        var a = mediaUtil.insertMedia();
        var b = mediaUtil.insertMedia();
        var c = mediaUtil.insertMedia();
        var post = socialPostService.create(new CreateSocialPostRequest("x", List.of(a, b, c)));

        mediaTrashService.delete(List.of(b));
        var hidden = socialPostService.get(post.postId());
        // Il frontend riordina solo i media che vede: c prima di a
        socialPostService.update(post.postId(), new UpdateSocialPostRequest("x", "", null, PostStatus.DRAFT, List.of(), List.of(c, a)));
        mediaTrashService.restore(List.of(b));

        assertEquals(List.of(a, c), ids(hidden.media()));
        assertEquals(List.of(c, b, a), ids(socialPostService.get(post.postId()).media()));
        assertEquals(3, socialPostService.list().getFirst().mediaCount());
    }

    @Test
    void purge_removesTheMediaFromThePostAndTheEmptyPostStays() {
        var a = mediaUtil.insertMedia();
        var post = socialPostService.create(new CreateSocialPostRequest("x", List.of(a)));

        mediaTrashService.delete(List.of(a));
        mediaTrashService.purge(List.of(a));

        assertEquals(List.of(), socialPostService.get(post.postId()).media());
        assertEquals(0, socialPostService.list().getFirst().mediaCount());
    }

    @Test
    void addMedia_appendsOnlyTheNewOnes() {
        var a = mediaUtil.insertMedia();
        var b = mediaUtil.insertMedia();
        var post = socialPostService.create(new CreateSocialPostRequest("x", List.of(a)));

        var updated = socialPostService.addMedia(post.postId(), List.of(b, a));

        assertEquals(List.of(a, b), ids(updated.media()));
    }

    @Test
    void list_showsCoverCountAndStatus() {
        var a = mediaUtil.insertMedia();
        var b = mediaUtil.insertMedia();
        var post = socialPostService.create(new CreateSocialPostRequest("x", List.of(b, a)));

        var summary = socialPostService.list().getFirst();

        assertEquals(post.postId(), summary.postId());
        assertEquals(b, summary.cover().mediaId());
        assertEquals(2, summary.mediaCount());
        assertEquals(PostStatus.DRAFT, summary.status());
    }

    @Test
    void delete_removesThePostButNotItsMedia() {
        var a = mediaUtil.insertMedia();
        var post = socialPostService.create(new CreateSocialPostRequest("x", List.of(a)));

        socialPostService.delete(post.postId());

        assertTrue(socialPostService.list().isEmpty());
        assertTrue(mediaService.summary(a).isPresent());
    }

    @Test
    void summary_listsThePostsOfTheMedia() {
        var a = mediaUtil.insertMedia();
        var post = publish(socialPostService.create(new CreateSocialPostRequest("Estate", List.of(a))), LocalDate.of(2025, 8, 1));

        var posts = mediaService.summary(a).orElseThrow().posts();

        assertEquals(1, posts.size());
        assertEquals(post.postId(), posts.getFirst().postId());
        assertEquals("Estate", posts.getFirst().title());
        assertEquals(PostStatus.PUBLISHED, posts.getFirst().status());
        assertEquals(LocalDate.of(2025, 8, 1), posts.getFirst().publishDate());
    }

    @Test
    void search_byPostState() {
        var inDraft = mediaUtil.insertMedia();
        var published = mediaUtil.insertMedia();
        var never = mediaUtil.insertMedia();
        socialPostService.create(new CreateSocialPostRequest("x", List.of(inDraft)));
        publish(socialPostService.create(new CreateSocialPostRequest("y", List.of(published))), LocalDate.of(2025, 8, 1));

        assertEquals(sorted(inDraft, published), sorted(search(PostFilter.IN_POST)));
        assertEquals(List.of(published), search(PostFilter.PUBLISHED));
        assertEquals(sorted(inDraft, never), sorted(search(PostFilter.NEVER_PUBLISHED)));
    }

    private SocialPostDto publish(SocialPostDto post, LocalDate day) {
        return socialPostService.update(post.postId(), new UpdateSocialPostRequest(post.title(), post.caption(), day, PostStatus.PUBLISHED, post.tags(), ids(post.media())));
    }

    private List<UUID> search(PostFilter filter) {
        var request = new MediaSearchRequestDto(null, null, null, null, null, null, null, null, null, null, null, null, "desc", null, 50, null, null, null, filter);
        return ids(mediaService.search(request).items());
    }

    private static List<UUID> sorted(UUID... ids) {
        return sorted(List.of(ids));
    }

    private static List<UUID> sorted(List<UUID> ids) {
        return ids.stream().sorted().toList();
    }

    private static List<UUID> ids(List<MediaSummaryDto> items) {
        return items.stream().map(MediaSummaryDto::mediaId).toList();
    }
}
