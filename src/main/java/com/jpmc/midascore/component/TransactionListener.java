package com.jpmc.midascore.component;

import com.jpmc.midascore.entity.TransactionRecord;
import com.jpmc.midascore.entity.UserRecord;
import com.jpmc.midascore.repository.TransactionRecordRepository;
import com.jpmc.midascore.repository.UserRepository;
import com.jpmc.midascore.foundation.Transaction;
import com.jpmc.midascore.foundation.Incentive;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class TransactionListener {

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TransactionRecordRepository transactionRecordRepository;

    @KafkaListener(topics = "transactions", groupId = "midas-group")
    public void listen(Transaction txn) {

        System.out.println("LISTENER CALLED"); // 🔥 debug

        UserRecord sender = userRepository.findById(txn.getSenderId()).orElse(null);
        UserRecord recipient = userRepository.findById(txn.getRecipientId()).orElse(null);

        if (sender == null || recipient == null) return;
        if (sender.getBalance() < txn.getAmount()) return;

        // Incentive API
        String url = "http://localhost:8080/incentive";

        ResponseEntity<Incentive> response =
                restTemplate.postForEntity(url, txn, Incentive.class);

        double incentiveAmount = response.getBody().getAmount();

        sender.setBalance((float)(sender.getBalance() - txn.getAmount()));
        recipient.setBalance(
                (float)(recipient.getBalance() + txn.getAmount() + incentiveAmount)
        );

        userRepository.save(sender);
        userRepository.save(recipient);

        TransactionRecord record = new TransactionRecord();
        record.setAmount((double) txn.getAmount());
        record.setSender(sender);
        record.setRecipient(recipient);
        record.setIncentive(incentiveAmount);

        transactionRecordRepository.save(record);

        // 🔥 PRINT WILBUR
        System.out.println("Wilbur Balance: " + userRepository.findByName("wilbur").getBalance());
    }
}