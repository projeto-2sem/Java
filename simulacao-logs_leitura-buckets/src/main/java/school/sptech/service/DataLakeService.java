package school.sptech.service;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Bucket;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.File;
import java.util.List;

public class DataLakeService {

    private final String nomeBucket;

    public DataLakeService(String nomeBucket) {
        this.nomeBucket = nomeBucket;
    }

    public void listarBucket(S3Client s3Client) {
        try {
            List<Bucket> buckets = s3Client.listBuckets().buckets();

            System.out.println("Lista de buckets:");

            for (Bucket bucket : buckets) {
                System.out.println("- " + bucket.name());
            }

        } catch (S3Exception e) {
            System.err.println("Erro ao listar buckets: " + e.getMessage());
        }
    }

    public List<S3Object> listarObjetosCamada(S3Client s3Client, String prefixo) {
        ListObjectsV2Request requisicao = ListObjectsV2Request.builder()
                .bucket(nomeBucket)
                .prefix(prefixo)
                .build();

        return s3Client.listObjectsV2(requisicao).contents();
    }

    public String lerConteudoObjeto(S3Client s3Client, String s3Key) {
        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(nomeBucket)
                .key(s3Key)
                .build();

        return s3Client.getObject(
                getRequest,
                ResponseTransformer.toBytes()
        ).asUtf8String();
    }

    public void lerConteudoCamada(S3Client s3Client, String prefixo) {
        System.out.println("\nLEITURA DO PREFIXO: " + prefixo.toUpperCase());

        try {
            List<S3Object> objetos = listarObjetosCamada(s3Client, prefixo);

            if (objetos.isEmpty()) {
                System.out.println("Nenhum arquivo encontrado no prefixo " + prefixo);
                return;
            }

            for (S3Object objeto : objetos) {
                if (objeto.key().equals(prefixo)) {
                    continue;
                }
                System.out.println("\nArquivo S3: " + objeto.key());
                System.out.println("Tamanho: " + objeto.size() + " bytes");

                String conteudo = lerConteudoObjeto(s3Client, objeto.key());

                System.out.println("Conteúdo do arquivo:");
                System.out.println(conteudo);
            }

        } catch (S3Exception e) {
            System.err.println(
                    "Erro de S3 ao listar camada " + prefixo
                            + ": " + e.getMessage()
            );

        } catch (Exception e) {
            System.err.println(
                    "Erro geral ao ler camada " + prefixo
                            + ": " + e.getMessage()
            );
        }
    }

    public void fazerUpload(S3Client s3Client, String prefixo, File arquivoLocal) {
        System.out.println("\nUPLOAD PARA PREFIXO: " + prefixo.toUpperCase());

        try {
            String s3Key = prefixo + arquivoLocal.getName();

            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(nomeBucket)
                    .key(s3Key)
                    .build();

            s3Client.putObject(
                    putObjectRequest,
                    RequestBody.fromFile(arquivoLocal)
            );
            System.out.println("Upload concluído com sucesso! Chave S3: " + s3Key);

        } catch (Exception e) {
            System.err.println("Falha ao realizar o upload: " + e.getMessage());
        }
    }
}