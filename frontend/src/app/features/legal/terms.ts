import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import {
  APP_NAME, CONTACT_EMAIL, LEGAL_UPDATED, RESPONSIBLE_CITY, RESPONSIBLE_NAME,
} from '../../core/app-info';

@Component({
  selector: 'app-termos',
  imports: [RouterLink],
  styleUrl: './legal.scss',
  template: `
    <main class="legal" id="conteudo">
      <a class="back" routerLink="/">← Voltar</a>
      <h1>Termos de uso</h1>
      <p class="updated">Atualizado em {{ updated }}</p>

      <h2>1. Quem somos</h2>
      <p>
        O {{ app }} é um sistema online para acompanhar propostas e negociações comerciais.
        É operado por {{ name }}, pessoa física, residente em {{ city }}
        (contato: <a [href]="'mailto:' + email">{{ email }}</a>).
      </p>

      <h2>2. Aceite</h2>
      <p>
        Ao criar uma conta ou usar o {{ app }}, você declara que leu e concorda com estes
        termos e com a <a routerLink="/privacidade">Política de privacidade</a>. Se não
        concordar, não use o serviço.
      </p>

      <h2>3. Conta e acesso</h2>
      <ul>
        <li>Você deve informar dados verdadeiros e manter sua senha em segredo.</li>
        <li>Quem cria a conta em nome de uma empresa declara ter autorização para isso.</li>
        <li>Você é responsável pelas ações feitas com a sua conta e pelas pessoas que convidar.</li>
      </ul>

      <h2>4. Uso permitido</h2>
      <p>É proibido usar o serviço para:</p>
      <ul>
        <li>atividades ilegais ou que violem direitos de terceiros;</li>
        <li>inserir dados pessoais de terceiros sem base legal para isso;</li>
        <li>tentar acessar contas ou dados de outras empresas, ou burlar medidas de segurança;</li>
        <li>sobrecarregar, copiar ou fazer engenharia reversa do sistema.</li>
      </ul>

      <h2>5. Seus dados</h2>
      <p>
        Os dados que você ou sua empresa inserem (clientes, negócios, propostas, valores)
        continuam sendo seus. Você nos autoriza a armazená-los e processá-los apenas para
        prestar o serviço. Os detalhes estão na Política de privacidade.
      </p>

      <h2>6. Fase inicial, planos e pagamento</h2>
      <p>
        O {{ app }} está em fase inicial. O uso pode ser gratuito ou em condições combinadas
        com cada cliente. Qualquer cobrança será informada com clareza antes de começar, e
        você poderá cancelar antes disso.
      </p>

      <h2>7. Resultados e alertas</h2>
      <p>
        Os alertas, os valores "parados" e "recuperados" e demais indicadores são calculados
        a partir dos dados que você insere. Servem como apoio à decisão e <strong>não
        garantem resultado de vendas</strong>. A qualidade dos números depende do uso
        correto e da atualização dos dados.
      </p>

      <h2>8. Disponibilidade</h2>
      <p>
        Buscamos manter o serviço disponível, mas não garantimos funcionamento ininterrupto.
        Pode haver manutenções, falhas e mudanças. Recomendamos que você mantenha cópia das
        informações que considerar essenciais.
      </p>

      <h2>9. Responsabilidade</h2>
      <p>
        Na medida permitida pela lei, não respondemos por lucros cessantes, perda de
        negócios ou danos indiretos decorrentes do uso ou da indisponibilidade do serviço.
        Nada nestes termos limita direitos que a lei assegure a você e que não possam ser
        afastados por contrato.
      </p>

      <h2>10. Propriedade intelectual</h2>
      <p>
        O código, o nome, a marca e o layout do {{ app }} pertencem ao responsável pelo
        serviço. Você recebe apenas o direito de usar o sistema enquanto sua conta estiver
        ativa.
      </p>

      <h2>11. Encerramento</h2>
      <p>
        Você pode pedir o cancelamento da conta e a exclusão dos dados a qualquer momento
        pelo e-mail de contato. Podemos suspender contas que violem estes termos ou coloquem
        o serviço ou outros usuários em risco.
      </p>

      <h2>12. Mudanças</h2>
      <p>
        Podemos atualizar estes termos. Quando a mudança for relevante, avisaremos por
        e-mail ou no sistema. Continuar usando depois do aviso significa que você concorda.
      </p>

      <h2>13. Lei e foro</h2>
      <p>
        Estes termos seguem a lei brasileira. Fica eleito o foro de {{ city }} para resolver
        qualquer disputa, salvo regra legal que determine outro foro a seu favor.
      </p>

      <h2>14. Contato</h2>
      <p><a [href]="'mailto:' + email">{{ email }}</a></p>
    </main>
  `,
})
export class TermosPage {
  readonly app = APP_NAME;
  readonly email = CONTACT_EMAIL;
  readonly name = RESPONSIBLE_NAME;
  readonly city = RESPONSIBLE_CITY;
  readonly updated = LEGAL_UPDATED;
}