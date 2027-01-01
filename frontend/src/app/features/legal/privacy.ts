import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import {
  APP_NAME, CONTACT_EMAIL, LEGAL_UPDATED, RESPONSIBLE_CITY, RESPONSIBLE_NAME,
} from '../../core/app-info';

@Component({
  selector: 'app-privacidade',
  imports: [RouterLink],
  styleUrl: './legal.scss',
  template: `
    <main class="legal" id="conteudo">
      <a class="back" routerLink="/">← Voltar</a>
      <h1>Política de privacidade</h1>
      <p class="updated">Atualizado em {{ updated }}</p>

      <p>
        Esta política explica como o {{ app }} trata dados pessoais, conforme a Lei Geral de
        Proteção de Dados (LGPD, Lei 13.709/2018).
      </p>

      <h2>1. Quem é o responsável</h2>
      <p>
        {{ name }}, pessoa física, {{ city }}. Contato e canal do encarregado de dados:
        <a [href]="'mailto:' + email">{{ email }}</a>.
      </p>

      <h2>2. Nosso papel</h2>
      <ul>
        <li>
          <strong>Dados da sua conta</strong> (nome, e-mail, acesso): somos o controlador.
        </li>
        <li>
          <strong>Dados que sua empresa insere</strong> (clientes, contatos, negócios,
          propostas, valores): sua empresa é a controladora e nós somos operadores, ou seja,
          tratamos esses dados apenas para prestar o serviço, seguindo as instruções dela.
        </li>
      </ul>

      <h2>3. Que dados tratamos</h2>
      <ul>
        <li>Cadastro: nome, e-mail, senha (guardada de forma protegida, nunca em texto aberto), empresa e função.</li>
        <li>Conteúdo inserido por você ou pela sua empresa: nomes e contatos de clientes, negócios, propostas, valores, anotações e histórico de alterações.</li>
        <li>Dados técnicos: endereço IP, navegador, data e hora de acesso e registros de segurança.</li>
        <li>Comunicações: e-mails de alerta e resumo enviados pelo sistema.</li>
      </ul>

      <h2>4. Para que usamos e em que base legal</h2>
      <table>
        <thead><tr><th>Finalidade</th><th>Base legal</th></tr></thead>
        <tbody>
          <tr><td>Criar e manter sua conta, prestar o serviço, enviar alertas e resumos</td><td>Execução de contrato</td></tr>
          <tr><td>Segurança, prevenção a fraudes e limite de tentativas de acesso</td><td>Legítimo interesse</td></tr>
          <tr><td>Suporte e comunicação sobre o serviço</td><td>Execução de contrato / legítimo interesse</td></tr>
          <tr><td>Cumprir obrigações legais</td><td>Obrigação legal</td></tr>
        </tbody>
      </table>
      <p>Não vendemos dados e não os usamos para publicidade.</p>

      <h2>5. Com quem compartilhamos</h2>
      <p>
        Apenas com prestadores necessários ao funcionamento, como hospedagem do servidor e
        envio de e-mail, que tratam os dados sob nossas instruções. Também podemos
        compartilhar dados se uma lei ou ordem de autoridade exigir. Se algum prestador
        estiver fora do Brasil, adotaremos as garantias previstas na LGPD.
      </p>

      <h2>6. Por quanto tempo guardamos</h2>
      <p>
        Enquanto a conta estiver ativa. Depois do cancelamento ou do pedido de exclusão,
        apagamos ou anonimizamos os dados, salvo os que precisarmos manter por obrigação
        legal ou para defesa em processos. Cópias de segurança podem demorar um pouco mais
        para serem removidas.
      </p>

      <h2>7. Seus direitos</h2>
      <p>Você pode pedir, pelo e-mail de contato:</p>
      <ul>
        <li>confirmação de que tratamos seus dados e acesso a eles;</li>
        <li>correção de dados incompletos ou desatualizados;</li>
        <li>anonimização, bloqueio ou exclusão de dados desnecessários ou tratados em desacordo com a lei;</li>
        <li>portabilidade, quando aplicável;</li>
        <li>informações sobre compartilhamento;</li>
        <li>revogação de consentimento, quando essa for a base usada.</li>
      </ul>
      <p>
        Se seus dados foram inseridos por uma empresa cliente (por exemplo, você é cliente
        dela), o pedido também pode ser feito diretamente a essa empresa. Você ainda pode
        reclamar à Autoridade Nacional de Proteção de Dados (ANPD).
      </p>

      <h2>8. Segurança</h2>
      <p>
        Usamos conexão criptografada (HTTPS), controle de acesso por empresa para que uma
        empresa não veja dados de outra, senhas protegidas, limite de tentativas de login e
        registro de alterações. Nenhum sistema é totalmente imune a falhas. Em caso de
        incidente relevante, avisaremos os afetados e a autoridade, conforme a lei.
      </p>

      <h2>9. E-mails do sistema</h2>
      <p>
        Enviamos alertas e resumos ligados ao uso do serviço. Você pode desativar os resumos
        nas configurações da conta.
      </p>

      <h2>10. Cookies e armazenamento local</h2>
      <p>
        Usamos apenas o armazenamento do navegador necessário para manter você conectado e
        para o funcionamento do sistema. Não usamos cookies de publicidade.
      </p>

      <h2>11. Menores de idade</h2>
      <p>O serviço é voltado a empresas e profissionais e não é destinado a menores de 18 anos.</p>

      <h2>12. Mudanças nesta política</h2>
      <p>
        Podemos atualizar esta política. Mudanças relevantes serão avisadas por e-mail ou no
        sistema. A versão vigente fica sempre nesta página.
      </p>

      <h2>13. Contato</h2>
      <p>
        Dúvidas ou pedidos: <a [href]="'mailto:' + email">{{ email }}</a>.
        Veja também os <a routerLink="/termos">Termos de uso</a>.
      </p>
    </main>
  `,
})
export class PrivacidadePage {
  readonly app = APP_NAME;
  readonly email = CONTACT_EMAIL;
  readonly name = RESPONSIBLE_NAME;
  readonly city = RESPONSIBLE_CITY;
  readonly updated = LEGAL_UPDATED;
}