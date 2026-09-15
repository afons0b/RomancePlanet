package romance.planet.project.security.keys;

import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import romance.planet.project.JwtTestSupport;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtKeyLoaderTests {
    private final JwtKeyLoader loader = new JwtKeyLoader();

    @Test
    void loadsUsablePairAndClosesBothStreams() throws Exception {
        var properties = JwtTestSupport.testProperties();
        var publicStream = spy(new ByteArrayInputStream(properties.publicKey().getContentAsByteArray()));
        var privateStream = spy(new ByteArrayInputStream(properties.privateKey().getContentAsByteArray()));
        Resource publicResource = mock(Resource.class);
        Resource privateResource = mock(Resource.class);
        when(publicResource.getInputStream()).thenReturn(publicStream);
        when(privateResource.getInputStream()).thenReturn(privateStream);
        var pair = loader.load(publicResource, privateResource);
        verify(publicStream).close();
        verify(privateStream).close();
        byte[] challenge = "test-pair".getBytes(StandardCharsets.UTF_8);
        var signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(pair.privateKey());
        signature.update(challenge);
        byte[] signed = signature.sign();
        signature.initVerify(pair.publicKey());
        signature.update(challenge);
        assertThat(signature.verify(signed)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void malformedKeyHasOnlySafeMessage(boolean publicKey) {
        var properties = JwtTestSupport.testProperties();
        var invalid = new ByteArrayResource("private-material-marker".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> loader.load(publicKey ? invalid : properties.publicKey(),
                publicKey ? properties.privateKey() : invalid))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(publicKey
                        ? "Chave pública JWT ausente, ilegível ou inválida; esperado RSA X.509 PEM"
                        : "Chave privada JWT ausente, ilegível ou inválida; esperado RSA PKCS#8 PEM")
                .hasNoCause();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void ioFailureDoesNotExposeOriginalException(boolean publicKey) throws Exception {
        var properties = JwtTestSupport.testProperties();
        Resource broken = mock(Resource.class);
        when(broken.getInputStream()).thenThrow(new IOException("sensitive-resource-detail"));
        assertThatThrownBy(() -> loader.load(publicKey ? broken : properties.publicKey(),
                publicKey ? properties.privateKey() : broken))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(publicKey
                        ? "Chave pública JWT ausente, ilegível ou inválida; esperado RSA X.509 PEM"
                        : "Chave privada JWT ausente, ilegível ou inválida; esperado RSA PKCS#8 PEM")
                .hasNoCause();
    }
}
