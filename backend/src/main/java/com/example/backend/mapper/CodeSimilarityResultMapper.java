package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.similarity.CodeSimilarityResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface CodeSimilarityResultMapper extends BaseMapper<CodeSimilarityResult> {

    @Select("SELECT DISTINCT csr.* FROM code_similarity_results csr " +
            "WHERE csr.exam_id = #{examId} " +
            "ORDER BY csr.similarity_score DESC")
    List<CodeSimilarityResult> findByExamId(@Param("examId") Long examId);

    @Select("SELECT DISTINCT csr.* FROM code_similarity_results csr " +
            "WHERE csr.exam_id = #{examId} AND csr.question_id = #{questionId} " +
            "ORDER BY csr.similarity_score DESC")
    List<CodeSimilarityResult> findByExamIdAndQuestionId(@Param("examId") Long examId, @Param("questionId") Long questionId);
}
