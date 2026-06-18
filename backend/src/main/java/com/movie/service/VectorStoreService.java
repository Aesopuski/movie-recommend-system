package com.movie.service;

import com.movie.entity.Movie;
import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.DataType;
import io.milvus.grpc.SearchResults;
import io.milvus.param.IndexType;
import io.milvus.param.MetricType;
import io.milvus.param.R;
import io.milvus.param.collection.*;
import io.milvus.param.dml.DeleteParam;
import io.milvus.param.dml.InsertParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.param.dml.UpsertParam;
import io.milvus.param.index.CreateIndexParam;
import io.milvus.response.SearchResultsWrapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class VectorStoreService {

    @Autowired
    private EmbeddingService embeddingService;

    @Autowired
    private MovieService movieService;

    // 注入真正的 Milvus 客户端
    @Autowired
    private MilvusServiceClient milvusClient;

    // 定义 Milvus 集合名称 (相当于 MySQL 的表名)
    private static final String COLLECTION_NAME = "movie_collection";
    private static final String FIELD_ID = "movieId";
    private static final String FIELD_VECTOR = "movieVector";
    // OpenAI 的 text-embedding-3-small 维度是 1536
    private static final int VECTOR_DIM = 1536;
    private volatile boolean collectionReady = false;

    @PostConstruct
    public void init() {
        if (!embeddingService.isConfigured()) {
            System.out.println("向量库跳过初始化：未配置 Embedding API Key");
            return;
        }
        try {
            System.out.println("🚀 正在初始化 Milvus 向量数据库...");

            // 1. 检查“表”是否存在，如果不存在则自动建表
            initCollection();
            collectionReady = true;

            // 2. 将数据同步到 Milvus 中（你可以按需注释掉，避免每次重启都全量同步）
            syncAllMoviesToVectorStore();

            System.out.println("✅ Milvus 向量数据库初始化完成！");
        } catch (Exception e) {
            System.err.println("❌ Milvus 初始化失败: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 核心逻辑：在 Milvus 中“建表”和“建索引”
     */
    private void initCollection() {
        // 检查集合是否存在
        R<Boolean> hasCollection = milvusClient.hasCollection(
                HasCollectionParam.newBuilder().withCollectionName(COLLECTION_NAME).build()
        );

        if (hasCollection.getData() != null && hasCollection.getData()) {
            System.out.println("集合 " + COLLECTION_NAME + " 已存在，直接加载...");
            milvusClient.loadCollection(LoadCollectionParam.newBuilder().withCollectionName(COLLECTION_NAME).build());
            return;
        }

        System.out.println("集合不存在，开始创建 Milvus 集合 (建表)...");

        // 1. 定义主键列 (movieId)
        FieldType movieIdField = FieldType.newBuilder()
                .withName(FIELD_ID)
                .withDataType(DataType.Int64)
                .withPrimaryKey(true)
                .withAutoID(false)
                .build();

        // 2. 定义向量列 (movieVector)
        FieldType vectorField = FieldType.newBuilder()
                .withName(FIELD_VECTOR)
                .withDataType(DataType.FloatVector)
                .withDimension(VECTOR_DIM)
                .build();

        // 3. 执行建表
        CreateCollectionParam createParam = CreateCollectionParam.newBuilder()
                .withCollectionName(COLLECTION_NAME)
                .withDescription("电影向量推荐知识库")
                .addFieldType(movieIdField)
                .addFieldType(vectorField)
                .build();
        milvusClient.createCollection(createParam);

        // 4. 为向量列创建索引 (使用 IVF_FLAT 聚类索引，COSINE 余弦相似度)
        System.out.println("正在为向量构建索引...");
        CreateIndexParam indexParam = CreateIndexParam.newBuilder()
                .withCollectionName(COLLECTION_NAME)
                .withFieldName(FIELD_VECTOR)
                .withIndexType(IndexType.IVF_FLAT)
                .withMetricType(MetricType.COSINE)
                .withExtraParam("{\"nlist\":1024}")
                .withSyncMode(Boolean.TRUE)
                .build();
        milvusClient.createIndex(indexParam);

        // 5. 将集合加载到内存中以供查询
        milvusClient.loadCollection(LoadCollectionParam.newBuilder().withCollectionName(COLLECTION_NAME).build());
        System.out.println("建表与索引构建完毕！");
    }

    public boolean isVectorSearchAvailable() {
        return embeddingService.isConfigured();
    }

    public int syncAllMoviesToVectorStore() {
        ensureCollectionReady();
        List<Movie> movies = movieService.getAllMovies();
        int count = 0;
        for (Movie movie : movies) {
            try {
                upsertMovieToVectorStore(movie, false);
                count++;
            } catch (Exception e) {
                System.err.println("同步电影失败 ID " + movie.getId() + ": " + e.getMessage());
            }
        }
        flushCollection();
        System.out.println("成功向 Milvus 同步了 " + count + " 部电影的向量数据。");
        return count;
    }

    /**
     * 将电影文本转换为向量，并插入 Milvus
     */
    public void upsertMovieToVectorStore(Movie movie) {
        upsertMovieToVectorStore(movie, true);
    }

    private void upsertMovieToVectorStore(Movie movie, boolean flushAfterWrite) {
        ensureCollectionReady();
        if (movie == null || movie.getId() == null) {
            throw new IllegalArgumentException("电影或电影 ID 不能为空");
        }

        // 1. 拼接要向量化的文本
        String content = buildMovieContent(movie);

        // 2. 调用外部大模型生成浮点数组
        float[] embedding = embeddingService.generateEmbedding(content);
        List<Float> vectorList = new ArrayList<>();
        for (float f : embedding) {
            vectorList.add(f);
        }

        // 3. 组装插入 Milvus 的字段数据
        List<InsertParam.Field> fields = new ArrayList<>();
        fields.add(new InsertParam.Field(FIELD_ID, Collections.singletonList(movie.getId())));
        fields.add(new InsertParam.Field(FIELD_VECTOR, Collections.singletonList(vectorList)));

        // 4. 执行 upsert，避免同一 movieId 重复插入造成旧向量残留
        UpsertParam upsertParam = UpsertParam.newBuilder()
                .withCollectionName(COLLECTION_NAME)
                .withFields(fields)
                .build();
        R<?> response = milvusClient.upsert(upsertParam);
        if (response.getStatus() != R.Status.Success.getCode()) {
            throw new IllegalStateException("Milvus upsert 失败: " + response.getMessage());
        }
        if (flushAfterWrite) {
            flushCollection();
        }
    }

    private String buildMovieContent(Movie movie) {
        StringBuilder sb = new StringBuilder();
        sb.append("电影名称：").append(movie.getTitle()).append("\n");
        sb.append("上映年份：").append(movie.getYear()).append("\n");
        sb.append("评分：").append(movie.getScore()).append("\n");
        sb.append("类型：").append(movie.getGenre()).append("\n");
        sb.append("导演：").append(movie.getDirector()).append("\n");
        sb.append("主演：").append(movie.getActors()).append("\n");
        if (movie.getDescription() != null) {
            sb.append("简介：").append(movie.getDescription()).append("\n");
        }
        return sb.toString();
    }

    /**
     * 真正的 Milvus 向量相似度检索
     */
    public List<Movie> searchSimilarMovies(String query, int topK) {
        if (!isVectorSearchAvailable()) {
            return movieService.findRelatedMoviesFromDatabase(query, topK);
        }
        try {
            ensureCollectionReady();
            // 1. 把用户的提问转化为向量
            float[] queryEmbedding = embeddingService.generateEmbedding(query);
            List<Float> vectorList = new ArrayList<>();
            for (float f : queryEmbedding) {
                vectorList.add(f);
            }

            // 2. 构建 Milvus 搜索参数
            SearchParam searchParam = SearchParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME)
                    .withMetricType(MetricType.COSINE) // 使用余弦相似度
                    .withOutFields(Collections.singletonList(FIELD_ID)) // 告诉 Milvus 返回时把 movieId 带上
                    .withTopK(topK)
                    .withVectors(Collections.singletonList(vectorList))
                    .withVectorFieldName(FIELD_VECTOR)
                    .withParams("{\"nprobe\":10}") // 搜索精度参数
                    .build();

            // 3. 发起极速搜索
            R<SearchResults> respSearch = milvusClient.search(searchParam);
            if (respSearch.getStatus() != R.Status.Success.getCode()) {
                System.err.println("Milvus 搜索失败: " + respSearch.getMessage());
                return movieService.findRelatedMoviesFromDatabase(query, topK);
            }

            // 4. 解析结果，提取召回的 Movie IDs
            SearchResultsWrapper wrapper = new SearchResultsWrapper(respSearch.getData().getResults());
            List<Long> movieIds = new ArrayList<>();

            // 获取第一组查询向量的结果（我们只传了一个 query）
            List<SearchResultsWrapper.IDScore> scores = wrapper.getIDScore(0);
            for (SearchResultsWrapper.IDScore score : scores) {
                movieIds.add(score.getLongID());
            }

            // 5. 去 MySQL 数据库查出完整的电影信息并返回
            if (movieIds.isEmpty()) {
                return movieService.findRelatedMoviesFromDatabase(query, topK);
            }

            // 保持 Milvus 返回的相似度排序
            List<Movie> movies = movieService.getMoviesByIds(movieIds);
            Map<Long, Movie> movieMap = movies.stream().collect(Collectors.toMap(Movie::getId, m -> m));

            return movieIds.stream()
                    .map(movieMap::get)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

        } catch (Exception e) {
            System.err.println("向量检索发生异常: " + e.getMessage());
            e.printStackTrace();
            return movieService.findRelatedMoviesFromDatabase(query, topK);
        }
    }

    public void deleteMovieFromVectorStore(Long movieId) {
        if (movieId == null || !embeddingService.isConfigured()) {
            return;
        }
        try {
            ensureCollectionReady();
            DeleteParam deleteParam = DeleteParam.newBuilder()
                    .withCollectionName(COLLECTION_NAME)
                    .withExpr(FIELD_ID + " in [" + movieId + "]")
                    .build();
            R<?> response = milvusClient.delete(deleteParam);
            if (response.getStatus() != R.Status.Success.getCode()) {
                System.err.println("Milvus 删除失败 ID " + movieId + ": " + response.getMessage());
            } else {
                flushCollection();
            }
        } catch (Exception e) {
            System.err.println("删除 Milvus 向量失败 ID " + movieId + ": " + e.getMessage());
        }
    }

    private void ensureCollectionReady() {
        if (!embeddingService.isConfigured()) {
            throw new IllegalStateException("未配置 Embedding API Key，无法同步 Milvus 候选池");
        }
        if (!collectionReady) {
            initCollection();
            collectionReady = true;
        }
    }

    private void flushCollection() {
        try {
            FlushParam flushParam = FlushParam.newBuilder()
                    .addCollectionName(COLLECTION_NAME)
                    .withSyncFlush(Boolean.TRUE)
                    .build();
            milvusClient.flush(flushParam);
        } catch (Exception e) {
            System.err.println("Milvus flush 失败: " + e.getMessage());
        }
    }
}
