import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class Main {

    static class Account {
        private final int id;
        private long balance;

        public Account(int id, long initialBalance) {
            this.id = id;
            this.balance = initialBalance;
        }
    }

    static class Bank {
        private final List<Account> accounts = new ArrayList<>();
        private final List<String> journal = Collections.synchronizedList(new ArrayList<String>());

        public int createAccount(long initialBalance) {
            if (initialBalance < 0) {
                throw new IllegalArgumentException("Начальный баланс не может быть отрицательным");
            }

            int id = accounts.size();
            Account account = new Account(id, initialBalance);
            accounts.add(account);
            addToJournal("Создан счет " + id + ", начальный баланс: " + initialBalance);
            return id;
        }

        private Account getAccount(int accountId) {
            if (accountId < 0 || accountId >= accounts.size()) {
                throw new IllegalArgumentException("Счета с номером " + accountId + " не существует");
            }

            return accounts.get(accountId);
        }

        private void addToJournal(String message) {
            String threadName = Thread.currentThread().getName();
            journal.add(threadName + ": " + message);
        }

        public boolean deposit(int accountId, long amount) {
            if (amount <= 0) {
                System.out.println("Сумма пополнения должна быть положительной");
                return false;
            }

            Account account = getAccount(accountId);

            synchronized (account) {
                account.balance += amount;
                addToJournal("Пополнение счета " + accountId + " на " + amount + ", новый баланс: " + account.balance);
            }

            return true;
        }

        public boolean withdraw(int accountId, long amount) {
            if (amount <= 0) {
                System.out.println("Сумма снятия должна быть положительной");
                return false;
            }

            Account account = getAccount(accountId);

            synchronized (account) {
                if (account.balance < amount) {
                    addToJournal("Отказ в снятии со счета " + accountId + ": недостаточно денег. Баланс: " + account.balance + ", запрошено: " + amount);
                    return false;
                }

                account.balance -= amount;
                addToJournal("Снятие со счета " + accountId + ": " + amount + ", новый баланс: " + account.balance);
            }

            return true;
        }

        public boolean transfer(int fromId, int toId, long amount) {
            if (amount <= 0) {
                return false;
            }

            if (fromId == toId) {
                addToJournal("Перевод отклонен: отправитель и получатель совпадают");
                return false;
            }

            Account from = getAccount(fromId);
            Account to = getAccount(toId);
            Account first;
            Account second;

            if (from.id < to.id) {
                first = from;
                second = to;
            } else {
                first = to;
                second = from;
            }

            synchronized (first) {
                synchronized (second) {
                    if (from.balance < amount) {
                        addToJournal("Перевод " + fromId + " -> " + toId + " отклонен: недостаточно денег. Баланс: " + from.balance + ", сумма перевода: " + amount);
                        return false;
                    }

                    from.balance -= amount;
                    to.balance += amount;
                    addToJournal("Перевод " + fromId + " -> " + toId + ": " + amount + ". Баланс отправителя: " + from.balance + ", баланс получателя: " + to.balance);
                    return true;
                }
            }
        }

        public long getTotalBalance() {
            long total = 0;

            for (Account account : accounts) {
                synchronized (account) {
                    total += account.balance;
                }
            }

            return total;
        }

        public void printAccounts() {
            System.out.println("\nБалансы счетов:");

            for (Account account : accounts) {
                synchronized (account) {
                    System.out.println("Счет " + account.id + ": " + account.balance);
                }
            }
        }

        public void printLastJournal(int count) {
            System.out.println("\nПоследние записи журнала:");

            synchronized (journal) {
                int start = Math.max(0, journal.size() - count);

                for (int i = start; i < journal.size(); i++) {
                    System.out.println(journal.get(i));
                }
            }
        }

        public int getJournalSize() {
            return journal.size();
        }
    }

    public static void main(String[] args) throws InterruptedException {
        Bank bank = new Bank();
        final int accountCount = 5;

        for (int i = 0; i < accountCount; i++) {
            bank.createAccount(1000);
        }

        System.out.println("Общая сумма после создания счетов: " + bank.getTotalBalance());

        bank.deposit(0, 500);
        bank.withdraw(1, 200);
        bank.withdraw(2, 100000);

        long totalBeforeTransfers = bank.getTotalBalance();

        final int threadCount = 8;
        final int transfersPerThread = 500;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            Runnable task = () -> {
                Random random = new Random();

                for (int j = 0; j < transfersPerThread; j++) {
                    int from = random.nextInt(accountCount);
                    int to;

                    do {
                        to = random.nextInt(accountCount);
                    } while (to == from);

                    long amount = 1 + random.nextInt(300);
                    bank.transfer(from, to, amount);
                }
            };

            threads[i] = new Thread(task, "Поток " + (i + 1));
            threads[i].start();
        }

        for (int i = 0; i < threadCount; i++) {
            threads[i].join();
        }

        long totalAfterTransfers = bank.getTotalBalance();

        bank.printAccounts();

        System.out.println("\nОбщая сумма до переводов: " + totalBeforeTransfers);
        System.out.println("Общая сумма после переводов: " + totalAfterTransfers);

        if (totalBeforeTransfers == totalAfterTransfers) {
            System.out.println("OK: общая сумма сохранилась");
        } else {
            System.out.println("Ошибка: общая сумма денег изменилась");
        }

        System.out.println("Всего записей в журнале: " + bank.getJournalSize());
        bank.printLastJournal(10);
    }
}
