package net.youssfi.transactionservice.agents;


import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import net.youssfi.transactionservice.entities.Transaction;
import net.youssfi.transactionservice.entities.TransactionStatus;
import net.youssfi.transactionservice.repository.TransactionRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j //@Slf4j ici te permet de
// tracer et déboguer facilement ce que fait ton
// agent IA ou tes méthodes d’accès aux transactions
public class TransactionAiTools {
    private TransactionRepository transactionRepository;
    public TransactionAiTools(TransactionRepository transactionRepository) {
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
