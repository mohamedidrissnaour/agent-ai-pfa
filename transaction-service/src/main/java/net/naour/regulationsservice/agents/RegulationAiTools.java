package net.naour.regulationsservice.agents;


import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import net.naour.regulationsservice.entities.Transaction;
import net.naour.regulationsservice.entities.TransactionStatus;
import net.naour.regulationsservice.repository.TransactionRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j //@Slf4j ici te permet de
// tracer et déboguer facilement ce que fait ton
// agent IA ou tes méthodes d’accès aux transactions
public class RegulationAiTools {
    private TransactionRepository transactionRepository;
    public RegulationAiTools(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Tool("Get All Transactions")
    private List<Transaction> getAllTransactions() {
        return transactionRepository.findAll();
    }

    @Tool("Get All Transactions By Account ID")
    private List<Transaction> getAllTransactionsByAccountID(Long accountID) {
        return transactionRepository.findByAccountId(accountID);
    }

    @Tool("Update Transaction Status")
    public Transaction updateTransactionStatus(Long transactionId, TransactionStatus transactionStatus) {
        Transaction transaction = transactionRepository.findById(transactionId).get();
        transaction.setStatus(transactionStatus);
        transactionRepository.save(transaction);
        return transaction;
    }
}
