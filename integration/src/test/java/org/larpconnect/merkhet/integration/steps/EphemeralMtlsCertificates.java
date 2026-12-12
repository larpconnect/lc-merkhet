package org.larpconnect.merkhet.integration.steps;

import java.io.IOException;
import java.io.Writer;
import java.math.BigInteger;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.CertIOException;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509ExtensionUtils;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.util.io.pem.PemObject;
import org.bouncycastle.util.io.pem.PemWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runtime generator for ephemeral ECDSA P-256 mTLS certificates used by {@link
 * PostgisTestContainer}.
 */
public final class EphemeralMtlsCertificates {

  private static final Logger logger = LoggerFactory.getLogger(EphemeralMtlsCertificates.class);
  private static final String EC_CURVE = "secp256r1";
  private static final String SIGNATURE_ALGORITHM = "SHA256withECDSA";
  private static final Duration VALIDITY_BACKDATE = Duration.ofMinutes(5);

  private static Duration validityPeriod() {
    return Duration.ofDays(7);
  }

  private final Path caCertPath;
  private final Path serverCertPath;
  private final Path serverKeyPath;
  private final Path clientCertPath;
  private final Path clientKeyPath;

  private EphemeralMtlsCertificates(
      Path caCertPath,
      Path serverCertPath,
      Path serverKeyPath,
      Path clientCertPath,
      Path clientKeyPath) {
    this.caCertPath = caCertPath;
    this.serverCertPath = serverCertPath;
    this.serverKeyPath = serverKeyPath;
    this.clientCertPath = clientCertPath;
    this.clientKeyPath = clientKeyPath;
  }

  /**
   * Generates an in-memory ECDSA P-256 CA plus signed PostgreSQL server and client mTLS leaf
   * artifacts inside a temporary directory cleaned up on JVM shutdown. The CA private key is never
   * written to disk.
   *
   * @param containerHost Testcontainers Docker host name or IP address
   * @return paths to the generated certificate and key files
   */
  public static EphemeralMtlsCertificates generate(String containerHost) {
    try {
      Path tempDir = Files.createTempDirectory("merkhet-it-mtls-");
      registerShutdownCleanup(tempDir);

      SecureRandom random = newSecureRandom();
      KeyPair caKeyPair = generateEcKeyPair(random);
      X509Certificate caCert = signCaCertificate(caKeyPair, random);

      KeyPair serverKeyPair = generateEcKeyPair(random);
      X509Certificate serverCert =
          signServerCertificate(
              caCert, caKeyPair, serverKeyPair.getPublic(), containerHost, random);

      KeyPair clientKeyPair = generateEcKeyPair(random);
      X509Certificate clientCert =
          signClientCertificate(caCert, caKeyPair, clientKeyPair.getPublic(), random);

      return writeArtifacts(tempDir, caCert, serverCert, serverKeyPair, clientCert, clientKeyPair);
    } catch (IOException | GeneralSecurityException | OperatorCreationException ex) {
      throw new IllegalStateException("Failed to generate ephemeral mTLS certificates", ex);
    }
  }

  public Path caCertPath() {
    return caCertPath;
  }

  public Path serverCertPath() {
    return serverCertPath;
  }

  public Path serverKeyPath() {
    return serverKeyPath;
  }

  public Path clientCertPath() {
    return clientCertPath;
  }

  public Path clientKeyPath() {
    return clientKeyPath;
  }

  private static EphemeralMtlsCertificates writeArtifacts(
      Path tempDir,
      X509Certificate caCert,
      X509Certificate serverCert,
      KeyPair serverKeyPair,
      X509Certificate clientCert,
      KeyPair clientKeyPair)
      throws IOException, CertificateException {
    Path caCertPath = tempDir.resolve("ca.crt");
    Path serverCertPath = tempDir.resolve("server.crt");
    Path serverKeyPath = tempDir.resolve("server.key");
    Path clientCertPath = tempDir.resolve("client.crt");
    Path clientKeyPath = tempDir.resolve("client.pk8");

    writePemObject(caCertPath, "CERTIFICATE", caCert.getEncoded());
    writePemObject(serverCertPath, "CERTIFICATE", serverCert.getEncoded());
    writePemObject(serverKeyPath, "PRIVATE KEY", encodePkcs8(serverKeyPair.getPrivate()));
    restrictPrivateKeyPermissions(serverKeyPath);
    writePemObject(clientCertPath, "CERTIFICATE", clientCert.getEncoded());
    Files.write(clientKeyPath, encodePkcs8(clientKeyPair.getPrivate()));
    restrictPrivateKeyPermissions(clientKeyPath);

    return newCertificates(
        caCertPath, serverCertPath, serverKeyPath, clientCertPath, clientKeyPath);
  }

  private static void restrictPrivateKeyPermissions(Path keyPath) throws IOException {
    if (Files.getFileStore(keyPath).supportsFileAttributeView(PosixFileAttributeView.class)) {
      Files.setPosixFilePermissions(
          keyPath, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
    }
  }

  private static byte[] encodePkcs8(PrivateKey privateKey) {
    if (!"PKCS#8".equals(privateKey.getFormat())) {
      throw new IllegalStateException(
          "Expected PKCS#8 private key format, got: " + privateKey.getFormat());
    }
    byte[] encoded = privateKey.getEncoded();
    if (encoded == null || encoded.length == 0) {
      throw new IllegalStateException("Private key encoding was empty");
    }
    return encoded;
  }

  private static KeyPair generateEcKeyPair(SecureRandom random) throws GeneralSecurityException {
    KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
    generator.initialize(newEcSpec(), random);
    return generator.generateKeyPair();
  }

  private static X509Certificate signCaCertificate(KeyPair caKeyPair, SecureRandom random)
      throws CertIOException,
          NoSuchAlgorithmException,
          OperatorCreationException,
          CertificateException {
    X500Name subject = newX500Name("CN=merkhet-it-ca");
    Instant now = Instant.now();
    JcaX509v3CertificateBuilder builder =
        newCertBuilder(
            subject,
            newPositiveSerial(random),
            Date.from(now.minus(VALIDITY_BACKDATE)),
            Date.from(now.plus(validityPeriod())),
            subject,
            caKeyPair.getPublic());
    JcaX509ExtensionUtils extUtils = newExtensionUtils();
    builder.addExtension(Extension.basicConstraints, true, newCaBasicConstraints());
    builder.addExtension(
        Extension.keyUsage, true, newKeyUsage(KeyUsage.keyCertSign | KeyUsage.cRLSign));
    builder.addExtension(
        Extension.subjectKeyIdentifier,
        false,
        extUtils.createSubjectKeyIdentifier(caKeyPair.getPublic()));
    return signAndConvert(builder, caKeyPair.getPrivate());
  }

  private static X509Certificate signServerCertificate(
      X509Certificate caCert,
      KeyPair caKeyPair,
      PublicKey serverPublicKey,
      String containerHost,
      SecureRandom random)
      throws CertIOException,
          NoSuchAlgorithmException,
          OperatorCreationException,
          CertificateException {
    X500Name issuer = newX500Name(caCert.getSubjectX500Principal().getName());
    X500Name subject = newX500Name("CN=postgres");
    Instant now = Instant.now();
    JcaX509v3CertificateBuilder builder =
        newCertBuilder(
            issuer,
            newPositiveSerial(random),
            Date.from(now.minus(VALIDITY_BACKDATE)),
            Date.from(now.plus(validityPeriod())),
            subject,
            serverPublicKey);
    addLeafExtensions(
        builder, caKeyPair.getPublic(), serverPublicKey, KeyPurposeId.id_kp_serverAuth);
    builder.addExtension(Extension.subjectAlternativeName, false, buildServerSans(containerHost));
    return signAndConvert(builder, caKeyPair.getPrivate());
  }

  private static X509Certificate signClientCertificate(
      X509Certificate caCert, KeyPair caKeyPair, PublicKey clientPublicKey, SecureRandom random)
      throws CertIOException,
          NoSuchAlgorithmException,
          OperatorCreationException,
          CertificateException {
    X500Name issuer = newX500Name(caCert.getSubjectX500Principal().getName());
    X500Name subject = newX500Name("CN=merkhet");
    Instant now = Instant.now();
    JcaX509v3CertificateBuilder builder =
        newCertBuilder(
            issuer,
            newPositiveSerial(random),
            Date.from(now.minus(VALIDITY_BACKDATE)),
            Date.from(now.plus(validityPeriod())),
            subject,
            clientPublicKey);
    addLeafExtensions(
        builder, caKeyPair.getPublic(), clientPublicKey, KeyPurposeId.id_kp_clientAuth);
    return signAndConvert(builder, caKeyPair.getPrivate());
  }

  private static void addLeafExtensions(
      JcaX509v3CertificateBuilder builder,
      PublicKey caPublicKey,
      PublicKey leafPublicKey,
      KeyPurposeId keyPurposeId)
      throws CertIOException, NoSuchAlgorithmException {
    JcaX509ExtensionUtils extUtils = newExtensionUtils();
    builder.addExtension(Extension.basicConstraints, true, newLeafBasicConstraints());
    builder.addExtension(Extension.keyUsage, true, newKeyUsage(KeyUsage.digitalSignature));
    builder.addExtension(Extension.extendedKeyUsage, false, newExtendedKeyUsage(keyPurposeId));
    builder.addExtension(
        Extension.subjectKeyIdentifier, false, extUtils.createSubjectKeyIdentifier(leafPublicKey));
    builder.addExtension(
        Extension.authorityKeyIdentifier,
        false,
        extUtils.createAuthorityKeyIdentifier(caPublicKey));
  }

  private static GeneralNames buildServerSans(String containerHost) {
    List<GeneralName> names = new ArrayList<>();
    names.add(newGeneralName(GeneralName.dNSName, "postgres"));
    names.add(newGeneralName(GeneralName.dNSName, "localhost"));
    names.add(newGeneralName(GeneralName.iPAddress, "127.0.0.1"));
    String trimmed = containerHost.trim();
    if (!trimmed.isEmpty() && !isStandardHost(trimmed)) {
      int tag = isIpLiteral(trimmed) ? GeneralName.iPAddress : GeneralName.dNSName;
      names.add(newGeneralName(tag, trimmed));
    }
    return newGeneralNames(names.toArray(GeneralName[]::new));
  }

  private static boolean isStandardHost(String host) {
    String normalized = host.toLowerCase(Locale.ROOT);
    return "postgres".equals(normalized)
        || "localhost".equals(normalized)
        || "127.0.0.1".equals(normalized);
  }

  private static boolean isIpLiteral(String host) {
    try {
      InetAddress.ofLiteral(host);
      return true;
    } catch (IllegalArgumentException ignored) {
      return false;
    }
  }

  private static X509Certificate signAndConvert(
      JcaX509v3CertificateBuilder builder, PrivateKey caPrivateKey)
      throws OperatorCreationException, CertificateException {
    ContentSigner signer = newContentSigner(caPrivateKey);
    X509CertificateHolder holder = builder.build(signer);
    return toX509Certificate(holder);
  }

  private static void writePemObject(Path path, String type, byte[] content) throws IOException {
    try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8);
        PemWriter pemWriter = newPemWriter(writer)) {
      pemWriter.writeObject(newPemObject(type, content));
    }
  }

  private static void registerShutdownCleanup(Path tempDir) {
    Runtime.getRuntime().addShutdownHook(newCleanupThread(tempDir));
  }

  private static void deleteRecursively(Path rootDir) {
    if (!Files.exists(rootDir)) {
      return;
    }
    try (Stream<Path> paths = Files.walk(rootDir)) {
      paths.sorted(Comparator.reverseOrder()).forEach(EphemeralMtlsCertificates::deleteQuietly);
    } catch (IOException ex) {
      logger.debug("Failed to walk ephemeral mTLS directory {}", rootDir, ex);
    }
  }

  private static void deleteQuietly(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException ex) {
      logger.debug("Failed to delete ephemeral mTLS artifact {}", path, ex);
    }
  }

  // --- Pure Factory Methods (isolated for ArchitectureRules.pureFactoryIsolation()) ---

  private static EphemeralMtlsCertificates newCertificates(
      Path caCertPath,
      Path serverCertPath,
      Path serverKeyPath,
      Path clientCertPath,
      Path clientKeyPath) {
    return new EphemeralMtlsCertificates(
        caCertPath, serverCertPath, serverKeyPath, clientCertPath, clientKeyPath);
  }

  private static SecureRandom newSecureRandom() {
    return new SecureRandom();
  }

  private static ECGenParameterSpec newEcSpec() {
    return new ECGenParameterSpec(EC_CURVE);
  }

  private static X500Name newX500Name(String dn) {
    return new X500Name(dn);
  }

  private static BigInteger newPositiveSerial(SecureRandom random) {
    return new BigInteger(128, random).setBit(127);
  }

  private static JcaX509v3CertificateBuilder newCertBuilder(
      X500Name issuer,
      BigInteger serial,
      Date notBefore,
      Date notAfter,
      X500Name subject,
      PublicKey publicKey) {
    return new JcaX509v3CertificateBuilder(issuer, serial, notBefore, notAfter, subject, publicKey);
  }

  private static JcaX509ExtensionUtils newExtensionUtils() throws NoSuchAlgorithmException {
    return new JcaX509ExtensionUtils();
  }

  private static BasicConstraints newCaBasicConstraints() {
    return new BasicConstraints(0);
  }

  private static BasicConstraints newLeafBasicConstraints() {
    return new BasicConstraints(false);
  }

  private static KeyUsage newKeyUsage(int bits) {
    return new KeyUsage(bits);
  }

  private static ExtendedKeyUsage newExtendedKeyUsage(KeyPurposeId purposeId) {
    return new ExtendedKeyUsage(purposeId);
  }

  private static GeneralName newGeneralName(int tag, String value) {
    return new GeneralName(tag, value);
  }

  private static GeneralNames newGeneralNames(GeneralName[] names) {
    return new GeneralNames(names);
  }

  private static ContentSigner newContentSigner(PrivateKey caPrivateKey)
      throws OperatorCreationException {
    return new JcaContentSignerBuilder(SIGNATURE_ALGORITHM).build(caPrivateKey);
  }

  private static X509Certificate toX509Certificate(X509CertificateHolder holder)
      throws CertificateException {
    return new JcaX509CertificateConverter().getCertificate(holder);
  }

  private static PemWriter newPemWriter(Writer writer) {
    return new PemWriter(writer);
  }

  private static PemObject newPemObject(String type, byte[] content) {
    return new PemObject(type, content);
  }

  private static Thread newCleanupThread(Path tempDir) {
    return new Thread(new CleanupTask(tempDir), "merkhet-it-mtls-cleanup");
  }

  private static final class CleanupTask implements Runnable {

    private final Path tempDir;

    private CleanupTask(Path tempDir) {
      this.tempDir = tempDir;
    }

    @Override
    public void run() {
      deleteRecursively(tempDir);
    }
  }
}
